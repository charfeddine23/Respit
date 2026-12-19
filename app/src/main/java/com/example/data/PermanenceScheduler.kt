package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class PermanenceRankCategory {
    SOLDIER,
    CORPORAL,
    MASTER_CORPORAL
}

enum class PermanenceRosterAvailability {
    AVAILABLE_ALL_MONTH,
    PARTIAL_LEAVE,
    ON_LEAVE_FULL_MONTH
}

data class PermanenceRosterMemberStat(
    val personnel: Personnel,
    val rankCategory: PermanenceRankCategory,
    val availability: PermanenceRosterAvailability,
    val activeLeaveStartMillis: Long?,
    val activeLeaveReturnMillis: Long?,
    val availableDaysInMonth: Int,
    val weekdayCount: Int,
    val weekendDaysCount: Int,
    val weekendBlocksCount: Int,
    val totalDaysCount: Int,
    val fairTargetDays: Double,
    val minRestGapDays: Int?,
    val cumulativeHistoricalDays: Int,
    val cumulativeHistoricalWeekends: Int,
    val upcomingDepartureStartMillis: Long? = null,
    val upcomingDepartureReturnMillis: Long? = null,
    val upcomingDepartureLeaveType: String? = null
) {
    val isProgrammedToGoHome: Boolean
        get() = upcomingDepartureStartMillis != null
}

data class PermanenceScheduleConflict(
    val dayOfMonth: Int,
    val dateMillis: Long,
    val personnel: Personnel,
    val isWeekendDay: Boolean,
    val conflictingLeave: LeaveRecord? = null
)

data class PermanenceDayEvaluation(
    val dayOfMonth: Int,
    val dateMillis: Long,
    val dayOfWeek: Int,
    val isWeekendDay: Boolean,
    val weekendGroupId: String,
    val assignment: PermanenceAssignment?,
    val assignedPersonnel: Personnel?,
    val restGapFromPreviousShiftDays: Int?,
    val hasLeaveConflict: Boolean,
    val conflictingLeave: LeaveRecord? = null,
    val assignedMemberUpcomingDeparture: LeaveRecord? = null
)

data class PermanenceMonthSummary(
    val yearMonth: String,
    val year: Int,
    val monthZeroBased: Int,
    val daysInMonth: Int,
    val totalAssignedDays: Int,
    val totalWeekendBlocks: Int,
    val eligiblePersonnelCount: Int,
    val availableThisMonthCount: Int,
    val onLeaveCount: Int,
    val fairnessSpreadDays: Int,
    val fairnessPercentage: Int,
    val minRestGapAcrossRoster: Int?,
    val dayEvaluations: List<PermanenceDayEvaluation>,
    val rosterStats: List<PermanenceRosterMemberStat>,
    val conflicts: List<PermanenceScheduleConflict>,
    val isBeforeStartMonth: Boolean = false,
    val isArchivedMonth: Boolean = false
) {
    val isReadOnlyMonth: Boolean
        get() = isBeforeStartMonth || isArchivedMonth
}

private data class DutyBlock(
    val id: String,
    val days: List<Int>,
    val dayMillisList: List<Long>,
    val isWeekend: Boolean,
    val weekendGroupId: String,
    val isPartialCarryFromPrevMonth: Boolean,
    val carryCandidatePersonnelId: Long? = null,
    val lookaheadNextMonthMillis: List<Long> = emptyList()
) {
    val startDay: Int get() = days.firstOrNull() ?: 0
    val endDay: Int get() = days.lastOrNull() ?: 0
    val startMillis: Long get() = dayMillisList.firstOrNull() ?: 0L
    val endMillis: Long get() = dayMillisList.lastOrNull() ?: 0L
    val length: Int get() = days.size
}

private data class MonthChainCursorState(
    val nextWeekendCursor: Int = 0,
    val nextWeekdayCursor: Int = 0,
    val deferredQueue: List<Long> = emptyList()
)

data class PermanenceChainedResult(
    val targetMonthAssignments: List<PermanenceAssignment>,
    val historyUpToTargetMonth: List<PermanenceAssignment>
)

data class PermanenceReprogramUpdate(
    val yearMonth: String,
    val assignments: List<PermanenceAssignment>
)

object PermanenceScheduler {

    private const val DAY_MS = 86_400_000L
    const val PERMANENCE_START_YEAR_MONTH = "2026-12"

    private fun normalizeArabicText(raw: String): String {
        return raw.trim()
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ٱ', 'ا')
            .replace('ة', 'ه')
            .lowercase(Locale.ROOT)
    }

    fun classifyEligibleRank(rawRank: String?): PermanenceRankCategory? {
        if (rawRank.isNullOrBlank()) return null
        val normalizedCanonical = normalizeRank(rawRank)
        when (normalizedCanonical) {
            "جندي - Djoundi / Soldat" -> return PermanenceRankCategory.SOLDIER
            "عريف - Caporal" -> return PermanenceRankCategory.CORPORAL
            "عريف أول - Caporal-Chef" -> return PermanenceRankCategory.MASTER_CORPORAL
        }
        val clean = normalizeArabicText(rawRank)
        val arPart = clean.substringBefore(" - ").trim()
        val frPart = clean.substringAfter(" - ", "").trim()
        return when {
            arPart == "عريف اول" || frPart.contains("caporal-chef") || frPart.contains("caporal chef") || clean == "master corporal" ->
                PermanenceRankCategory.MASTER_CORPORAL
            arPart == "عريف" || frPart == "caporal" || clean == "corporal" ->
                PermanenceRankCategory.CORPORAL
            arPart == "جندي" || arPart == "جندي اول" || frPart.contains("djoundi") || frPart.contains("soldat") || clean == "soldier" ->
                PermanenceRankCategory.SOLDIER
            else -> null
        }
    }

    fun isEligibleForPermanence(person: Personnel): Boolean {
        return !person.isDeleted && classifyEligibleRank(person.rank) != null
    }

    fun sortEligibleByCustomOrder(
        eligible: List<Personnel>,
        customOrderIds: List<Long> = emptyList()
    ): List<Personnel> {
        val baseSorted = eligible.sortedWith(compareBy<Personnel> { it.id }.thenBy { it.fullName })
        if (customOrderIds.isEmpty()) return baseSorted
        val rankInCustomOrder = customOrderIds.withIndex().associate { (idx, id) -> id to idx }
        return baseSorted.sortedWith(
            compareBy<Personnel> { rankInCustomOrder[it.id] ?: Int.MAX_VALUE }
                .thenBy { it.id }
                .thenBy { it.fullName }
        )
    }

    fun formatYearMonth(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", y, m)
    }

    fun parseYearMonth(yearMonth: String): Pair<Int, Int> {
        val parts = yearMonth.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val m = ((parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1).coerceIn(0, 11)
        return y to m
    }

    fun shiftYearMonth(yearMonth: String, deltaMonths: Int): String {
        val (y, m) = parseYearMonth(yearMonth)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return formatYearMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
    }

    fun compareYearMonths(a: String, b: String): Int {
        val (yA, mA) = parseYearMonth(a)
        val (yB, mB) = parseYearMonth(b)
        return (yA * 12 + mA).compareTo(yB * 12 + mB)
    }

    fun currentYearMonth(todayMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = todayMillis }
        return formatYearMonth(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
    }

    fun defaultActiveYearMonth(todayMillis: Long = System.currentTimeMillis()): String {
        val current = currentYearMonth(todayMillis)
        return if (compareYearMonths(current, PERMANENCE_START_YEAR_MONTH) < 0) {
            PERMANENCE_START_YEAR_MONTH
        } else current
    }

    fun clampToMinStartMonth(yearMonth: String): String {
        return if (compareYearMonths(yearMonth, PERMANENCE_START_YEAR_MONTH) < 0) {
            PERMANENCE_START_YEAR_MONTH
        } else yearMonth
    }

    fun isBeforeStartMonth(yearMonth: String): Boolean {
        return compareYearMonths(yearMonth, PERMANENCE_START_YEAR_MONTH) < 0
    }

    fun isArchivedMonth(
        yearMonth: String,
        todayMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (isBeforeStartMonth(yearMonth)) return false
        return compareYearMonths(yearMonth, currentYearMonth(todayMillis)) < 0
    }

    fun monthsBetweenInclusive(startYm: String, endYm: String): List<String> {
        if (compareYearMonths(startYm, endYm) > 0) return emptyList()
        val list = mutableListOf<String>()
        var cursor = startYm
        while (compareYearMonths(cursor, endYm) <= 0) {
            list += cursor
            cursor = shiftYearMonth(cursor, 1)
        }
        return list
    }

    fun isWeekendDayOfWeek(dayOfWeek: Int): Boolean {
        return dayOfWeek == Calendar.THURSDAY ||
            dayOfWeek == Calendar.FRIDAY ||
            dayOfWeek == Calendar.SATURDAY
    }

    fun weekendBlockEndStartMillis(dayMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = Personnel.toStartOfDay(dayMillis)
        }
        val addDays = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.THURSDAY -> 2
            Calendar.FRIDAY -> 1
            Calendar.SATURDAY -> 0
            else -> 0
        }
        if (addDays != 0) {
            cal.add(Calendar.DAY_OF_MONTH, addDays)
        }
        return Personnel.toStartOfDay(cal.timeInMillis)
    }

    fun isArchivedDay(
        dateMillis: Long,
        isWeekendDay: Boolean,
        todayMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val todayStart = Personnel.toStartOfDay(todayMillis)
        return if (isWeekendDay) {
            weekendBlockEndStartMillis(dateMillis) < todayStart
        } else {
            Personnel.toStartOfDay(dateMillis) < todayStart
        }
    }

    fun isArchivedAssignment(
        assignment: PermanenceAssignment,
        todayMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (isArchivedMonth(assignment.yearMonth, todayMillis)) return true
        return isArchivedDay(assignment.dateMillis, assignment.isWeekendDay, todayMillis)
    }

    fun computeWeekendGroupId(dayMillis: Long): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = Personnel.toStartOfDay(dayMillis)
        }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        if (!isWeekendDayOfWeek(dow)) return ""
        val backDays = when (dow) {
            Calendar.THURSDAY -> 0
            Calendar.FRIDAY -> -1
            Calendar.SATURDAY -> -2
            else -> 0
        }
        cal.add(Calendar.DAY_OF_MONTH, backDays)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(cal.timeInMillis))
    }

    /**
     * Checks whether [person] has an overlapping LeaveRecord (active, short leave, or future scheduled)
     * on [dayStartMillis].
     */
    fun findConflictingLeaveForDay(
        person: Personnel,
        dayStartMillis: Long,
        allLeaves: List<LeaveRecord>,
        todayStartMillis: Long = Personnel.toStartOfDay(System.currentTimeMillis())
    ): LeaveRecord? {
        val day = Personnel.toStartOfDay(dayStartMillis)
        val matchingLeaves = Personnel.findLeavesForPersonnel(person, allLeaves)
        for (leave in matchingLeaves) {
            if (leave.startDateMillis <= 0L || leave.returnDateMillis <= 0L) continue
            val lStart = Personnel.toStartOfDay(leave.startDateMillis)
            val lReturn = maxOf(lStart, Personnel.toStartOfDay(leave.returnDateMillis))
            val isFutureScheduled = lStart > todayStartMillis
            val isShort = isShortLeaveType(leave.leaveType)
            val matchesEarlyReturn = person.isReturnedToDuty && (
                (person.startDateMillis > 0L && Personnel.toStartOfDay(person.startDateMillis) == lStart) ||
                    leave.statusText.contains("مكتملة") ||
                    leave.statusText.contains("Completed", ignoreCase = true) ||
                    leave.statusText.contains("Terminé", ignoreCase = true) ||
                    leave.statusText.contains("Yemmed", ignoreCase = true)
                )
            // Early-return skips only non-short leaves that already started on/before today and were checked back in
            if (!isShort && !isFutureScheduled && matchesEarlyReturn && day >= todayStartMillis && lReturn > todayStartMillis) {
                continue
            }
            val overlaps = if (lStart == lReturn) {
                day == lStart
            } else {
                day >= lStart && day < lReturn
            }
            if (overlaps) {
                return leave
            }
        }
        if (!person.isReturnedToDuty && person.startDateMillis > 0L && person.returnDateMillis >= person.startDateMillis) {
            val pStart = Personnel.toStartOfDay(person.startDateMillis)
            val pReturn = maxOf(pStart, Personnel.toStartOfDay(person.returnDateMillis))
            val overlapsPersonWindow = if (pStart == pReturn) {
                day == pStart
            } else {
                day >= pStart && day < pReturn
            }
            if (overlapsPersonWindow) {
                return LeaveRecord(
                    id = -person.id.coerceAtLeast(1L),
                    personnelId = person.id,
                    personnelName = person.fullName,
                    personnelNameLatin = person.fullNameLatin,
                    rank = person.rank,
                    registrationNumber = person.registrationNumber,
                    leaveType = person.leaveType.ifBlank { "عطلة" },
                    startDateMillis = pStart,
                    returnDateMillis = pReturn,
                    durationDays = Personnel.inclusiveLeaveDays(pStart, pReturn)
                )
            }
        }
        return null
    }

    /**
     * Checks whether [person] is strictly ON LEAVE or has a scheduled leave on [dayStartMillis].
     * Keep rule: programmed leave excludes ONLY [startDay, returnDay) (or startDay when 1-day);
     * the person is NEVER deleted from permanence and resumes automatically from [returnDay] onward ("حتا يدخل").
     */
    fun isOnLeaveOnDay(
        person: Personnel,
        dayStartMillis: Long,
        allLeaves: List<LeaveRecord>,
        todayStartMillis: Long = Personnel.toStartOfDay(System.currentTimeMillis())
    ): Boolean {
        val day = Personnel.toStartOfDay(dayStartMillis)

        if (!person.isReturnedToDuty && person.startDateMillis > 0L && person.returnDateMillis > 0L) {
            val startDay = Personnel.toStartOfDay(person.startDateMillis)
            val returnDay = maxOf(startDay, Personnel.toStartOfDay(person.returnDateMillis))
            val overlapsActive = if (startDay == returnDay) {
                day == startDay
            } else {
                day >= startDay && day < returnDay
            }
            if (overlapsActive) {
                return true
            }
            // If overdue and still hasn't checked back in as of today, unavailable through today
            if (todayStartMillis > returnDay && day in returnDay..todayStartMillis) {
                return true
            }
        }

        return findConflictingLeaveForDay(person, day, allLeaves, todayStartMillis) != null
    }

    fun isExactReturnDay(
        person: Personnel,
        dayStartMillis: Long,
        allLeaves: List<LeaveRecord>
    ): Boolean {
        val day = Personnel.toStartOfDay(dayStartMillis)
        if (person.returnDateMillis > 0L && Personnel.toStartOfDay(person.returnDateMillis) == day) {
            return true
        }
        return Personnel.findLeavesForPersonnel(person, allLeaves).any {
            it.returnDateMillis > 0L && Personnel.toStartOfDay(it.returnDateMillis) == day
        }
    }

    fun findActiveOrUpcomingLeaveWindow(
        person: Personnel,
        monthStartMillis: Long,
        monthEndMillis: Long,
        allLeaves: List<LeaveRecord>,
        todayStartMillis: Long = Personnel.toStartOfDay(System.currentTimeMillis())
    ): Pair<Long, Long>? {
        val windows = mutableListOf<Pair<Long, Long>>()
        if (!person.isReturnedToDuty && person.startDateMillis > 0L && person.returnDateMillis > 0L) {
            windows += Personnel.toStartOfDay(person.startDateMillis) to Personnel.toStartOfDay(person.returnDateMillis)
        }
        Personnel.findLeavesForPersonnel(person, allLeaves).forEach { lr ->
            if (lr.startDateMillis > 0L && lr.returnDateMillis > 0L) {
                val ls = Personnel.toStartOfDay(lr.startDateMillis)
                val lrEnd = maxOf(ls, Personnel.toStartOfDay(lr.returnDateMillis))
                val isFutureScheduled = ls > todayStartMillis
                val isShort = isShortLeaveType(lr.leaveType)
                val matchesEarlyReturn = person.isReturnedToDuty && (
                    (person.startDateMillis > 0L && Personnel.toStartOfDay(person.startDateMillis) == ls) ||
                        lr.statusText.contains("مكتملة") ||
                        lr.statusText.contains("Completed", ignoreCase = true) ||
                        lr.statusText.contains("Terminé", ignoreCase = true) ||
                        lr.statusText.contains("Yemmed", ignoreCase = true)
                    )
                if (isFutureScheduled || isShort || !(matchesEarlyReturn && lrEnd > todayStartMillis)) {
                    windows += ls to lrEnd
                }
            }
        }
        return windows.firstOrNull { (s, e) ->
            (e > monthStartMillis || (s == e && s >= monthStartMillis)) && s <= monthEndMillis
        }
    }

    private fun buildMonthBlocks(
        year: Int,
        monthZeroBased: Int,
        previousMonthAssignments: List<PermanenceAssignment>
    ): List<DutyBlock> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val blocks = mutableListOf<DutyBlock>()

        val prevByWeekendGroup = previousMonthAssignments
            .filter { it.isWeekendDay && it.weekendGroupId.isNotBlank() }
            .groupBy { it.weekendGroupId }

        var day = 1
        while (day <= daysInMonth) {
            cal.set(Calendar.YEAR, year)
            cal.set(Calendar.MONTH, monthZeroBased)
            cal.set(Calendar.DAY_OF_MONTH, day)
            val dayStart = Personnel.toStartOfDay(cal.timeInMillis)
            val dow = cal.get(Calendar.DAY_OF_WEEK)

            if (isWeekendDayOfWeek(dow)) {
                val groupId = computeWeekendGroupId(dayStart)
                val weekendDays = mutableListOf<Int>()
                val weekendMillis = mutableListOf<Long>()
                val firstDayDow = dow

                while (day <= daysInMonth) {
                    cal.set(Calendar.YEAR, year)
                    cal.set(Calendar.MONTH, monthZeroBased)
                    cal.set(Calendar.DAY_OF_MONTH, day)
                    val curDow = cal.get(Calendar.DAY_OF_WEEK)
                    if (!isWeekendDayOfWeek(curDow)) break
                    val curStart = Personnel.toStartOfDay(cal.timeInMillis)
                    if (computeWeekendGroupId(curStart) != groupId) break
                    weekendDays += day
                    weekendMillis += curStart
                    day++
                }

                val isCarry = firstDayDow == Calendar.FRIDAY || firstDayDow == Calendar.SATURDAY
                val carryPerson = if (isCarry) {
                    prevByWeekendGroup[groupId]?.firstOrNull()?.personnelId
                } else null

                // Lookahead into next month if this weekend ends on Thursday or Friday
                val nextMonthDays = mutableListOf<Long>()
                val lastDayCal = Calendar.getInstance().apply {
                    timeInMillis = weekendMillis.last()
                }
                val lastDow = lastDayCal.get(Calendar.DAY_OF_WEEK)
                if (lastDow == Calendar.THURSDAY) {
                    nextMonthDays += Personnel.toStartOfDay(weekendMillis.last() + DAY_MS + DAY_MS / 2)
                    nextMonthDays += Personnel.toStartOfDay(weekendMillis.last() + 2 * DAY_MS + DAY_MS / 2)
                } else if (lastDow == Calendar.FRIDAY) {
                    nextMonthDays += Personnel.toStartOfDay(weekendMillis.last() + DAY_MS + DAY_MS / 2)
                }

                blocks += DutyBlock(
                    id = "W_$groupId",
                    days = weekendDays,
                    dayMillisList = weekendMillis,
                    isWeekend = true,
                    weekendGroupId = groupId,
                    isPartialCarryFromPrevMonth = isCarry,
                    carryCandidatePersonnelId = carryPerson,
                    lookaheadNextMonthMillis = nextMonthDays
                )
            } else {
                blocks += DutyBlock(
                    id = "D_$day",
                    days = listOf(day),
                    dayMillisList = listOf(dayStart),
                    isWeekend = false,
                    weekendGroupId = "",
                    isPartialCarryFromPrevMonth = false
                )
                day++
            }
        }

        return blocks
    }

    /**
     * Finalized Permanence du bureau scheduling engine:
     * 1. Core `dutyOrder` All-Time Sequence:
     *    - Eligible ranks strictly limited to Soldier (جندي), Corporal (عريف), Master Corporal (عريف أول).
     *    - `dutyOrder` is the initial all-time rotation sequence: every new month seamlessly continues
     *      from the cursor and pending deferred queue of the preceding month, NEVER resetting each month.
     *    - Weekend blocks (Thu+Fri+Sat) follow `dutyOrder` strictly in sequence, one person per week.
     *      When a weekend spans a month boundary (e.g. Thu 31 -> Fri 1 + Sat 2), the SAME person
     *      continues through Friday 1 and Saturday 2 of the new month.
     *    - Regular weekdays (Sun-Wed) follow `dutyOrder` as the baseline priority sequence.
     *    - Unavailable personnel (on leave or ineligible) are excluded automatically without counting as a swap.
     * 2. Conflict Prevention & One-Day Temporary Swap (المقايضة المؤقتة ليوم واحد):
     *    - If the next candidate in `dutyOrder` has a duty too close to the target date (e.g. Tue before Thu-Fri-Sat)
     *      or would work consecutive/back-to-back shifts, trigger a one-day temporary swap with the next eligible
     *      safe candidate, preserving the base `dutyOrder` flow and placing the deferred member into priority payback.
     * 3. Edge-Case Fallback Rule (الحماية ضد الحالات الحدية):
     *    - When no candidate meets the ideal rest gap (e.g. small roster or heavy overlapping leaves), pick the
     *      available candidate with the longest rest period since their last shift, preventing empty days or loops.
     */
    fun generateSchedule(
        yearMonth: String,
        allPersonnel: List<Personnel>,
        allLeaves: List<LeaveRecord>,
        existingMonthAssignments: List<PermanenceAssignment> = emptyList(),
        historicalAssignments: List<PermanenceAssignment> = emptyList(),
        preserveLocked: Boolean = true,
        todayMillis: Long = System.currentTimeMillis(),
        customOrderIds: List<Long> = emptyList(),
        freezeElapsedBeforeToday: Boolean = false
    ): List<PermanenceAssignment> {
        return generateScheduleWithHistory(
            yearMonth = yearMonth,
            allPersonnel = allPersonnel,
            allLeaves = allLeaves,
            existingMonthAssignments = existingMonthAssignments,
            historicalAssignments = historicalAssignments,
            preserveLocked = preserveLocked,
            todayMillis = todayMillis,
            customOrderIds = customOrderIds,
            freezeElapsedBeforeToday = freezeElapsedBeforeToday
        ).targetMonthAssignments
    }

    fun generateScheduleWithHistory(
        yearMonth: String,
        allPersonnel: List<Personnel>,
        allLeaves: List<LeaveRecord>,
        existingMonthAssignments: List<PermanenceAssignment> = emptyList(),
        historicalAssignments: List<PermanenceAssignment> = emptyList(),
        preserveLocked: Boolean = true,
        todayMillis: Long = System.currentTimeMillis(),
        customOrderIds: List<Long> = emptyList(),
        freezeElapsedBeforeToday: Boolean = false
    ): PermanenceChainedResult {
        if (isBeforeStartMonth(yearMonth)) {
            return PermanenceChainedResult(emptyList(), historicalAssignments)
        }

        val eligible = sortEligibleByCustomOrder(
            eligible = allPersonnel.filter { isEligibleForPermanence(it) },
            customOrderIds = customOrderIds
        )
        if (eligible.isEmpty()) {
            val preservedLocked = existingMonthAssignments
                .filter { it.isLocked && it.personnelId > 0L }
                .sortedBy { it.dayOfMonth }
            return PermanenceChainedResult(preservedLocked, historicalAssignments)
        }

        val historyByMonth = historicalAssignments.groupBy { it.yearMonth }.toMutableMap()
        val chainMonths = monthsBetweenInclusive(PERMANENCE_START_YEAR_MONTH, yearMonth)
        val accumulatedHistory = mutableListOf<PermanenceAssignment>()
        var cursorState = MonthChainCursorState()

        for (ym in chainMonths) {
            if (ym != yearMonth) {
                val savedForYm = historyByMonth[ym].orEmpty()
                val (ymRows, nextCursor) = simulateOrReplayMonth(
                    yearMonth = ym,
                    eligible = eligible,
                    allLeaves = allLeaves,
                    existingMonthAssignments = savedForYm,
                    priorHistory = accumulatedHistory,
                    initialCursorState = cursorState,
                    preserveLocked = true,
                    replayExistingOnly = savedForYm.isNotEmpty(),
                    todayMillis = todayMillis
                )
                accumulatedHistory += ymRows
                cursorState = nextCursor
            } else {
                val (targetRows, _) = simulateOrReplayMonth(
                    yearMonth = yearMonth,
                    eligible = eligible,
                    allLeaves = allLeaves,
                    existingMonthAssignments = existingMonthAssignments,
                    priorHistory = accumulatedHistory,
                    initialCursorState = cursorState,
                    preserveLocked = preserveLocked,
                    replayExistingOnly = false,
                    todayMillis = todayMillis,
                    freezeElapsedBeforeToday = freezeElapsedBeforeToday
                )
                accumulatedHistory += targetRows
                return PermanenceChainedResult(
                    targetMonthAssignments = targetRows,
                    historyUpToTargetMonth = accumulatedHistory
                )
            }
        }

        return PermanenceChainedResult(emptyList(), accumulatedHistory)
    }

    /**
     * Reprograms unlocked weekdays from the manually edited day onward across [editedYearMonth],
     * [targetFutureMonths] (always including the next month), strictly WITHOUT altering:
     * - Existing weekend blocks (Thu-Fri-Sat) in any month
     * - Custom personnel ordering (`customOrderIds`)
     * - Any locked days (`isLocked == true`)
     * - Days on or before [editedBlockEndDay] in [editedYearMonth]
     */
    fun reprogramFromManualEdit(
        editedYearMonth: String,
        editedBlockEndDay: Int,
        anchorEditedWeekday: Int?,
        allPersonnel: List<Personnel>,
        allLeaves: List<LeaveRecord>,
        historicalAssignments: List<PermanenceAssignment>,
        targetFutureMonths: List<String>,
        todayMillis: Long = System.currentTimeMillis(),
        customOrderIds: List<Long> = emptyList()
    ): List<PermanenceReprogramUpdate> {
        if (isBeforeStartMonth(editedYearMonth)) return emptyList()
        val eligible = sortEligibleByCustomOrder(
            eligible = allPersonnel.filter { isEligibleForPermanence(it) },
            customOrderIds = customOrderIds
        )
        if (eligible.isEmpty()) return emptyList()

        val futureChain = targetFutureMonths
            .filter { !isBeforeStartMonth(it) && compareYearMonths(it, editedYearMonth) > 0 }
            .distinct()
            .sortedWith { a, b -> compareYearMonths(a, b) }
        val maxTargetYm = futureChain.lastOrNull() ?: editedYearMonth

        val historyByMonth = historicalAssignments.groupBy { it.yearMonth }
        val allChainMonths = monthsBetweenInclusive(PERMANENCE_START_YEAR_MONTH, maxTargetYm)
        val accumulatedHistory = mutableListOf<PermanenceAssignment>()
        var cursorState = MonthChainCursorState()
        val updates = mutableListOf<PermanenceReprogramUpdate>()

        for (ym in allChainMonths) {
            val cmp = compareYearMonths(ym, editedYearMonth)
            if (cmp < 0) {
                val savedForYm = historyByMonth[ym].orEmpty()
                val (ymRows, nextCursor) = simulateOrReplayMonth(
                    yearMonth = ym,
                    eligible = eligible,
                    allLeaves = allLeaves,
                    existingMonthAssignments = savedForYm,
                    priorHistory = accumulatedHistory,
                    initialCursorState = cursorState,
                    preserveLocked = true,
                    replayExistingOnly = savedForYm.isNotEmpty(),
                    todayMillis = todayMillis
                )
                accumulatedHistory += ymRows
                cursorState = nextCursor
            } else if (cmp == 0) {
                val savedEdited = historyByMonth[ym].orEmpty()
                val (updatedEdited, nextCursor) = simulateOrReplayMonth(
                    yearMonth = ym,
                    eligible = eligible,
                    allLeaves = allLeaves,
                    existingMonthAssignments = savedEdited,
                    priorHistory = accumulatedHistory,
                    initialCursorState = cursorState,
                    preserveLocked = true,
                    replayExistingOnly = isArchivedMonth(ym, todayMillis) && savedEdited.isNotEmpty(),
                    todayMillis = todayMillis,
                    freezeThroughDayInclusive = editedBlockEndDay,
                    anchorEditedWeekday = anchorEditedWeekday,
                    preserveExistingWeekends = true,
                    freezeElapsedBeforeToday = true
                )
                accumulatedHistory += updatedEdited
                cursorState = nextCursor
                if (updatedEdited.isNotEmpty() && !isArchivedMonth(ym, todayMillis)) {
                    updates += PermanenceReprogramUpdate(ym, updatedEdited)
                }
            } else {
                val savedFuture = historyByMonth[ym].orEmpty()
                val (updatedFuture, nextCursor) = simulateOrReplayMonth(
                    yearMonth = ym,
                    eligible = eligible,
                    allLeaves = allLeaves,
                    existingMonthAssignments = savedFuture,
                    priorHistory = accumulatedHistory,
                    initialCursorState = cursorState,
                    preserveLocked = true,
                    replayExistingOnly = isArchivedMonth(ym, todayMillis) && savedFuture.isNotEmpty(),
                    todayMillis = todayMillis,
                    freezeThroughDayInclusive = 0,
                    anchorEditedWeekday = null,
                    preserveExistingWeekends = true,
                    freezeElapsedBeforeToday = true
                )
                accumulatedHistory += updatedFuture
                cursorState = nextCursor
                if (updatedFuture.isNotEmpty() && !isArchivedMonth(ym, todayMillis)) {
                    updates += PermanenceReprogramUpdate(ym, updatedFuture)
                }
            }
        }

        return updates
    }

    /**
     * Automatically removes and reassigns (or leaves unassigned if nobody is available)
     * any UNLOCKED regular weekday (Sun-Wed) whose assigned member is on leave / at home
     * or no longer eligible, and fills previously unassigned unlocked weekdays when eligible
     * personnel become available.
     *
     * Rules:
     * - Existing weekend blocks (Thu-Fri-Sat, whether locked or unlocked) are NEVER modified
     *   automatically (weekend adjustments remain manual-only).
     * - Locked days (`isLocked == true`) are NEVER modified automatically under any circumstance
     *   until unlocked manually.
     * - Returns null if no changes are needed.
     */
    fun resolveUnlockedWeekdayConflicts(
        yearMonth: String,
        existingMonthAssignments: List<PermanenceAssignment>,
        allPersonnel: List<Personnel>,
        allLeaves: List<LeaveRecord>,
        historicalAssignments: List<PermanenceAssignment> = emptyList(),
        todayMillis: Long = System.currentTimeMillis(),
        customOrderIds: List<Long> = emptyList()
    ): List<PermanenceAssignment>? {
        if (isBeforeStartMonth(yearMonth) || existingMonthAssignments.isEmpty()) return null

        val (year, monthZeroBased) = parseYearMonth(yearMonth)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val monthStartMillis = Personnel.toStartOfDay(cal.timeInMillis)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val todayStart = Personnel.toStartOfDay(todayMillis)

        val eligible = sortEligibleByCustomOrder(
            eligible = allPersonnel.filter { isEligibleForPermanence(it) },
            customOrderIds = customOrderIds
        )
        val eligibleById = eligible.associateBy { it.id }
        val orderIndexById = eligible.withIndex().associate { (index, p) -> p.id to index }

        val priorBeforeMonth = historicalAssignments
            .filter { it.dateMillis < monthStartMillis }
            .sortedWith(compareBy<PermanenceAssignment> { it.dateMillis }.thenBy { it.dayOfMonth })
        val prevMonthTail = priorBeforeMonth.filter { it.dateMillis >= monthStartMillis - 10 * DAY_MS }
        val priorTotalDaysByPerson = priorBeforeMonth.groupingBy { it.personnelId }.eachCount()

        val workingByDay = existingMonthAssignments.associateBy { it.dayOfMonth }.toMutableMap()
        val daysToResolve = mutableListOf<Int>()
        val dayMeta = HashMap<Int, Pair<Long, Int>>(daysInMonth)

        for (d in 1..daysInMonth) {
            val dMillis = Personnel.toStartOfDay(monthStartMillis + (d - 1L) * DAY_MS + DAY_MS / 2)
            val dCal = Calendar.getInstance().apply { timeInMillis = dMillis }
            val dow = dCal.get(Calendar.DAY_OF_WEEK)
            dayMeta[d] = dMillis to dow

            // Archived or completed past days (< todayStart) NEVER change
            val existingRow = workingByDay[d]
            if (dMillis < todayStart ||
                isArchivedDay(dMillis, isWeekendDayOfWeek(dow), todayStart) ||
                (existingRow != null && isArchivedAssignment(existingRow, todayStart))
            ) {
                continue
            }

            // Weekend days are manual-only -> NEVER auto-modify
            if (isWeekendDayOfWeek(dow)) continue

            // Locked weekdays -> NEVER auto-modify until lock is removed manually
            if (existingRow != null && existingRow.isLocked) continue

            if (existingRow != null) {
                val person = eligibleById[existingRow.personnelId]
                val needsRemoval = person == null || isOnLeaveOnDay(person, dMillis, allLeaves, todayStart)
                if (needsRemoval) {
                    workingByDay.remove(d)
                    daysToResolve += d
                }
            } else {
                // Fill previously unassigned unlocked weekdays once an eligible member becomes available
                if (eligible.any { !isOnLeaveOnDay(it, dMillis, allLeaves, todayStart) }) {
                    daysToResolve += d
                }
            }
        }

        if (daysToResolve.isEmpty()) return null

        fun restGapDays(aMillis: Long, bMillis: Long): Int {
            val a = Personnel.toStartOfDay(aMillis)
            val b = Personnel.toStartOfDay(bMillis)
            return ((abs(a - b) + DAY_MS / 2) / DAY_MS).toInt() - 1
        }

        fun analyzeRestProximityForDay(personId: Long, targetMillis: Long): Pair<Int, Boolean> {
            var bestMinGap = 999
            var closeToWeekend = false

            for (prev in prevMonthTail) {
                if (prev.personnelId == personId) {
                    val gap = restGapDays(prev.dateMillis, targetMillis)
                    if (gap < bestMinGap) bestMinGap = gap
                    if (prev.isWeekendDay && gap <= 2) closeToWeekend = true
                }
            }

            for ((_, row) in workingByDay) {
                if (row.personnelId != personId) continue
                val gap = restGapDays(row.dateMillis, targetMillis)
                if (gap < bestMinGap) bestMinGap = gap
                if (row.isWeekendDay && gap <= 2) closeToWeekend = true
            }

            return bestMinGap to closeToWeekend
        }

        fun elapsedSinceLastShift(personId: Long, targetMillis: Long): Int {
            var latestMillis: Long? = null
            for (prev in priorBeforeMonth) {
                if (prev.personnelId == personId && prev.dateMillis < targetMillis) {
                    if (latestMillis == null || prev.dateMillis > latestMillis) latestMillis = prev.dateMillis
                }
            }
            for ((_, row) in workingByDay) {
                if (row.personnelId == personId && row.dateMillis < targetMillis) {
                    if (latestMillis == null || row.dateMillis > latestMillis) latestMillis = row.dateMillis
                }
            }
            return if (latestMillis == null) {
                10_000
            } else {
                ((targetMillis - latestMillis + DAY_MS / 2) / DAY_MS).toInt().coerceAtLeast(0)
            }
        }

        val now = System.currentTimeMillis()
        for (d in daysToResolve) {
            val (dMillis, dow) = dayMeta[d] ?: continue
            val availableToday = eligible.filter { !isOnLeaveOnDay(it, dMillis, allLeaves, todayStart) }
            if (availableToday.isEmpty()) continue

            val idealRestGap = if (availableToday.size >= 4) 2 else 1

            val winner = availableToday.maxWithOrNull(
                compareBy<Personnel> { p ->
                    val (minGap, closeToWk) = analyzeRestProximityForDay(p.id, dMillis)
                    when {
                        minGap >= idealRestGap && !(closeToWk && minGap < 2) -> 3
                        minGap >= 1 && !closeToWk -> 2
                        minGap >= 1 -> 1
                        else -> 0
                    }
                }.thenBy { p ->
                    analyzeRestProximityForDay(p.id, dMillis).first.coerceAtMost(4)
                }.thenByDescending { p ->
                    workingByDay.values.count { it.personnelId == p.id }
                }.thenByDescending { p ->
                    (priorTotalDaysByPerson[p.id] ?: 0) + workingByDay.values.count { it.personnelId == p.id }
                }.thenBy { p ->
                    elapsedSinceLastShift(p.id, dMillis)
                }.thenByDescending { p ->
                    orderIndexById[p.id] ?: Int.MAX_VALUE
                }
            ) ?: continue

            val existingId = existingMonthAssignments.firstOrNull { it.dayOfMonth == d }?.id ?: 0L
            workingByDay[d] = PermanenceAssignment(
                id = existingId,
                yearMonth = yearMonth,
                dayOfMonth = d,
                dateMillis = dMillis,
                dayOfWeek = dow,
                isWeekendDay = false,
                weekendGroupId = "",
                personnelId = winner.id,
                isLocked = false,
                updatedAtMillis = now
            )
        }

        val originalSorted = existingMonthAssignments.sortedBy { it.dayOfMonth }
        val updatedSorted = workingByDay.values.sortedBy { it.dayOfMonth }
        val unchanged = originalSorted.size == updatedSorted.size &&
            originalSorted.zip(updatedSorted).all { (a, b) ->
                a.dayOfMonth == b.dayOfMonth &&
                    a.personnelId == b.personnelId &&
                    a.isLocked == b.isLocked &&
                    a.isWeekendDay == b.isWeekendDay
            }
        return if (unchanged) null else updatedSorted
    }

    private fun simulateOrReplayMonth(
        yearMonth: String,
        eligible: List<Personnel>,
        allLeaves: List<LeaveRecord>,
        existingMonthAssignments: List<PermanenceAssignment>,
        priorHistory: List<PermanenceAssignment>,
        initialCursorState: MonthChainCursorState,
        preserveLocked: Boolean,
        replayExistingOnly: Boolean,
        todayMillis: Long,
        freezeThroughDayInclusive: Int = 0,
        anchorEditedWeekday: Int? = null,
        preserveExistingWeekends: Boolean = false,
        freezeElapsedBeforeToday: Boolean = false
    ): Pair<List<PermanenceAssignment>, MonthChainCursorState> {
        val (year, monthZeroBased) = parseYearMonth(yearMonth)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val monthStartMillis = Personnel.toStartOfDay(cal.timeInMillis)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val todayStart = Personnel.toStartOfDay(todayMillis)

        val priorBeforeMonth = priorHistory
            .filter { it.dateMillis < monthStartMillis }
            .sortedWith(compareBy<PermanenceAssignment> { it.dateMillis }.thenBy { it.dayOfMonth })
        val prevMonthTail = priorBeforeMonth.filter { it.dateMillis >= monthStartMillis - 10 * DAY_MS }

        val blocks = buildMonthBlocks(year, monthZeroBased, prevMonthTail)
        val eligibleIds = eligible.map { it.id }.toSet()
        val eligibleById = eligible.associateBy { it.id }

        // Precompute daily availability per eligible person (leave excludes ONLY [startDay, returnDay))
        val availableDaysSetByPerson = eligible.associate { p ->
            val set = HashSet<Int>()
            for (d in 1..daysInMonth) {
                val dMillis = Personnel.toStartOfDay(monthStartMillis + (d - 1L) * DAY_MS + DAY_MS / 2)
                if (!isOnLeaveOnDay(p, dMillis, allLeaves, todayStart)) {
                    set += d
                }
            }
            p.id to set
        }

        // If replaying a persisted prior month with existing rows, preserve all persisted rows cleanly
        if (replayExistingOnly && existingMonthAssignments.isNotEmpty()) {
            val savedByDay = existingMonthAssignments.associateBy { it.dayOfMonth }
            val blockAssignments = arrayOfNulls<Long>(blocks.size)
            for (i in blocks.indices) {
                blockAssignments[i] = blocks[i].days.firstNotNullOfOrNull { d -> savedByDay[d]?.personnelId }
            }
            val nextCursorState = computeOutgoingCursorState(
                blocks = blocks,
                blockAssignments = blockAssignments,
                eligible = eligible,
                availableDaysSetByPerson = availableDaysSetByPerson,
                allLeaves = allLeaves,
                todayStart = todayStart,
                prevMonthTail = prevMonthTail,
                initialCursorState = initialCursorState
            )
            return existingMonthAssignments.sortedBy { it.dayOfMonth } to nextCursorState
        }

        // Archived months with saved data NEVER change under any circumstance
        if (isArchivedMonth(yearMonth, todayMillis) && existingMonthAssignments.isNotEmpty()) {
            val savedByDay = existingMonthAssignments.associateBy { it.dayOfMonth }
            val blockAssignments = arrayOfNulls<Long>(blocks.size)
            for (i in blocks.indices) {
                blockAssignments[i] = blocks[i].days.firstNotNullOfOrNull { d -> savedByDay[d]?.personnelId }
            }
            val nextCursorState = computeOutgoingCursorState(
                blocks = blocks,
                blockAssignments = blockAssignments,
                eligible = eligible,
                availableDaysSetByPerson = availableDaysSetByPerson,
                allLeaves = allLeaves,
                todayStart = todayStart,
                prevMonthTail = prevMonthTail,
                initialCursorState = initialCursorState
            )
            return existingMonthAssignments.sortedBy { it.dayOfMonth } to nextCursorState
        }

        // Map existing locked / preserved / frozen assignments first (preserving weekend unity).
        // Law 1: Locked days NEVER change until their lock is manually removed.
        val existingByDay = existingMonthAssignments.associateBy { it.dayOfMonth }
        val lockedByDay = existingMonthAssignments
            .filter { it.isLocked && it.personnelId > 0L }
            .associateBy { it.dayOfMonth }
        val frozenElapsedByDay = if (freezeElapsedBeforeToday) {
            existingMonthAssignments
                .filter { row ->
                    row.personnelId > 0L && (isArchivedAssignment(row, todayStart) || row.dateMillis < todayStart)
                }
                .associateBy { it.dayOfMonth }
        } else {
            existingMonthAssignments
                .filter { row -> row.personnelId > 0L && isArchivedAssignment(row, todayStart) }
                .associateBy { it.dayOfMonth }
        }

        // If nobody has any available day this month and no locked/archived rows exist, preserve cursor state without resetting
        if (availableDaysSetByPerson.values.all { it.isEmpty() } && lockedByDay.isEmpty() && frozenElapsedByDay.isEmpty()) {
            return emptyList<PermanenceAssignment>() to initialCursorState
        }

        val dutyOrder = eligible
        val orderIndexById = dutyOrder.withIndex().associate { (index, p) -> p.id to index }

        fun isPersonAvailableForBlock(personId: Long, block: DutyBlock): Boolean {
            val daySet = availableDaysSetByPerson[personId] ?: return false
            return block.days.all { it in daySet }
        }

        fun isPersonAlsoAvailableNextMonth(personId: Long, block: DutyBlock): Boolean {
            if (block.lookaheadNextMonthMillis.isEmpty()) return true
            val person = eligibleById[personId] ?: return false
            return block.lookaheadNextMonthMillis.all { nm ->
                !isOnLeaveOnDay(person, nm, allLeaves, todayStart)
            }
        }

        val blockAssignments = arrayOfNulls<Long>(blocks.size)
        val blockLocked = BooleanArray(blocks.size)
        val blockFixed = BooleanArray(blocks.size)

        for (i in blocks.indices) {
            val block = blocks[i]
            val lockedDay = block.days.firstNotNullOfOrNull { d -> lockedByDay[d] }
            if (lockedDay != null) {
                blockAssignments[i] = lockedDay.personnelId
                blockLocked[i] = true
                blockFixed[i] = true
                continue
            }

            if (preserveExistingWeekends && block.isWeekend) {
                val existingWkDay = block.days.firstNotNullOfOrNull { d ->
                    existingByDay[d]?.takeIf { it.personnelId > 0L }
                }
                if (existingWkDay != null) {
                    blockAssignments[i] = existingWkDay.personnelId
                    blockLocked[i] = existingWkDay.isLocked
                    blockFixed[i] = true
                    continue
                }
            }

            if (freezeThroughDayInclusive > 0 && block.endDay <= freezeThroughDayInclusive) {
                val frozenDay = block.days.firstNotNullOfOrNull { d ->
                    existingByDay[d]?.takeIf { it.personnelId > 0L }
                }
                if (frozenDay != null) {
                    blockAssignments[i] = frozenDay.personnelId
                    blockLocked[i] = frozenDay.isLocked
                    blockFixed[i] = true
                    continue
                }
            }

            val archivedOrElapsedBlock = block.days.any { d -> d in frozenElapsedByDay } ||
                (freezeElapsedBeforeToday && block.startMillis < todayStart)
            if (archivedOrElapsedBlock) {
                val elapsedRow = block.days.firstNotNullOfOrNull { d ->
                    frozenElapsedByDay[d] ?: existingByDay[d]?.takeIf { it.personnelId > 0L }
                }
                if (elapsedRow != null) {
                    blockAssignments[i] = elapsedRow.personnelId
                    blockLocked[i] = elapsedRow.isLocked
                    blockFixed[i] = true
                }
            }
        }

        fun restGapBetweenMillis(aStart: Long, aEnd: Long, bStart: Long, bEnd: Long): Int {
            return if (aEnd < bStart) {
                ((bStart - aEnd + DAY_MS / 2) / DAY_MS).toInt() - 1
            } else if (bEnd < aStart) {
                ((aStart - bEnd + DAY_MS / 2) / DAY_MS).toInt() - 1
            } else {
                -1
            }
        }

        // Returns Pair(minRestGapDays, touchesWeekendAtMinOrCloseGap)
        fun analyzeRestProximity(personId: Long, targetIdx: Int): Pair<Int, Boolean> {
            val target = blocks[targetIdx]
            var bestMinGap = 999
            var closeToWeekend = false

            prevMonthTail.forEach { prev ->
                if (prev.personnelId == personId) {
                    val gap = restGapBetweenMillis(prev.dateMillis, prev.dateMillis, target.startMillis, target.endMillis)
                    if (gap < bestMinGap) bestMinGap = gap
                    if (prev.isWeekendDay && gap <= 2) closeToWeekend = true
                }
            }

            for (i in blocks.indices) {
                if (i == targetIdx || blockAssignments[i] != personId) continue
                val other = blocks[i]
                val gap = restGapBetweenMillis(other.startMillis, other.endMillis, target.startMillis, target.endMillis)
                if (gap < bestMinGap) bestMinGap = gap
                if (other.isWeekend && gap <= 2) closeToWeekend = true
            }

            return bestMinGap to closeToWeekend
        }

        fun elapsedDaysSinceLastShiftBefore(personId: Long, targetStartMillis: Long): Int {
            var latestEndMillis: Long? = null

            for (prev in priorBeforeMonth) {
                if (prev.personnelId == personId && prev.dateMillis < targetStartMillis) {
                    if (latestEndMillis == null || prev.dateMillis > latestEndMillis) {
                        latestEndMillis = prev.dateMillis
                    }
                }
            }

            for (i in blocks.indices) {
                if (blockAssignments[i] == personId && blocks[i].endMillis < targetStartMillis) {
                    val endMs = blocks[i].endMillis
                    if (latestEndMillis == null || endMs > latestEndMillis) {
                        latestEndMillis = endMs
                    }
                }
            }

            return if (latestEndMillis == null) {
                10_000
            } else {
                ((targetStartMillis - latestEndMillis + DAY_MS / 2) / DAY_MS).toInt().coerceAtLeast(0)
            }
        }

        fun countAssignedDaysInMonth(personId: Long): Int {
            var sum = 0
            for (i in blocks.indices) {
                if (blockAssignments[i] == personId) sum += blocks[i].length
            }
            return sum
        }

        fun countAssignedWeekdaysInMonth(personId: Long): Int {
            var sum = 0
            for (i in blocks.indices) {
                if (!blocks[i].isWeekend && blockAssignments[i] == personId) sum += blocks[i].length
            }
            return sum
        }

        val priorTotalDaysByPerson = priorBeforeMonth.groupingBy { it.personnelId }.eachCount()
        val priorWeekendBlocksByPerson = priorBeforeMonth
            .filter { it.isWeekendDay }
            .groupBy { it.personnelId }
            .mapValues { (_, list) ->
                list.map { it.weekendGroupId.ifBlank { it.dateMillis.toString() } }.distinct().size
            }

        fun countAssignedWeekendBlocksInMonth(personId: Long): Int {
            val groups = HashSet<String>()
            for (i in blocks.indices) {
                if (blocks[i].isWeekend && blockAssignments[i] == personId) {
                    groups += blocks[i].weekendGroupId.ifBlank { blocks[i].id }
                }
            }
            return groups.size
        }

        fun cumulativeDaysCount(personId: Long): Int =
            (priorTotalDaysByPerson[personId] ?: 0) + countAssignedDaysInMonth(personId)

        fun cumulativeWeekendBlocksCount(personId: Long): Int =
            (priorWeekendBlocksByPerson[personId] ?: 0) + countAssignedWeekendBlocksInMonth(personId)

        // =========================================================================
        // STAGE 1: Weekend Blocks (Thu+Fri+Sat) continuing strictly from `initialCursorState`
        // Cross-month weekends (Thu 31 -> Fri 1 + Sat 2) ALWAYS continue with the exact
        // same person from the previous month WITHOUT consuming an extra Duty Order turn.
        // Strict Duty Order Rule + Ultra-Fair Returnee Guard:
        // When cumulative weekend/burden counts are balanced (<=1 weekend block diff and <4 days diff),
        // strictly follow Duty Order round-robin; if a member fell significantly behind (e.g., returned
        // from extended leave), intelligently balance weekends to the under-allocated safe candidate.
        // =========================================================================
        fun findNaturalWeekendOrderIdx(startCursor: Int, block: DutyBlock): Int? {
            for (offset in 0 until dutyOrder.size) {
                val candIdx = (startCursor + offset) % dutyOrder.size
                val cand = dutyOrder[candIdx]
                if (isPersonAvailableForBlock(cand.id, block) && isPersonAlsoAvailableNextMonth(cand.id, block)) {
                    return candIdx
                }
            }
            for (offset in 0 until dutyOrder.size) {
                val candIdx = (startCursor + offset) % dutyOrder.size
                val cand = dutyOrder[candIdx]
                if (isPersonAvailableForBlock(cand.id, block)) {
                    return candIdx
                }
            }
            return null
        }

        fun findSmartFairWeekendOrderIdx(startCursor: Int, block: DutyBlock): Int? {
            val naturalIdx = findNaturalWeekendOrderIdx(startCursor, block) ?: return null
            val lookaheadPool = (0 until dutyOrder.size).mapNotNull { offset ->
                val candIdx = (startCursor + offset) % dutyOrder.size
                val cand = dutyOrder[candIdx]
                if (isPersonAvailableForBlock(cand.id, block) && isPersonAlsoAvailableNextMonth(cand.id, block)) candIdx else null
            }
            val pool = lookaheadPool.ifEmpty {
                (0 until dutyOrder.size).mapNotNull { offset ->
                    val candIdx = (startCursor + offset) % dutyOrder.size
                    val cand = dutyOrder[candIdx]
                    if (isPersonAvailableForBlock(cand.id, block)) candIdx else null
                }
            }
            if (pool.size <= 1) return naturalIdx

            val naturalCand = dutyOrder[naturalIdx]
            val natWks = cumulativeWeekendBlocksCount(naturalCand.id)
            val natDays = cumulativeDaysCount(naturalCand.id)
            val minWks = pool.minOf { cumulativeWeekendBlocksCount(dutyOrder[it].id) }
            val minDays = pool.minOf { cumulativeDaysCount(dutyOrder[it].id) }

            val clearlyOverloaded = natWks >= minWks + 2 || (natWks > minWks && natDays >= minDays + 4)
            if (!clearlyOverloaded) return naturalIdx

            return pool
                .filter { cumulativeWeekendBlocksCount(dutyOrder[it].id) == minWks }
                .minWithOrNull(
                    compareBy<Int> { cumulativeDaysCount(dutyOrder[it].id) }
                        .thenBy { (it - startCursor + dutyOrder.size) % dutyOrder.size }
                ) ?: naturalIdx
        }

        var weekendCursor = initialCursorState.nextWeekendCursor.coerceIn(0, dutyOrder.lastIndex)

        val weekendIndices = blocks.indices.filter { blocks[it].isWeekend }
        for (idx in weekendIndices) {
            val block = blocks[idx]

            if (blockFixed[idx]) {
                // Cross-month carry block is a continuation of the previous month's Thursday block
                // and must NOT consume another Duty Order step.
                val isSameCarryOwner = block.isPartialCarryFromPrevMonth &&
                    block.carryCandidatePersonnelId != null &&
                    blockAssignments[idx] == block.carryCandidatePersonnelId
                if (!isSameCarryOwner) {
                    val naturalIdx = findNaturalWeekendOrderIdx(weekendCursor, block)
                    if (naturalIdx != null) {
                        weekendCursor = (naturalIdx + 1) % dutyOrder.size
                    }
                }
                continue
            }

            // Cross-month continuity: Friday/Saturday ALWAYS stay with Thursday's assignee from previous month
            val carryId = block.carryCandidatePersonnelId
            if (carryId != null && carryId in eligibleIds && isPersonAvailableForBlock(carryId, block)) {
                blockAssignments[idx] = carryId
                // Strict Duty Order: carry block continues prior month's weekend without shifting next turn
                continue
            }

            val chosenOrderIdx = findSmartFairWeekendOrderIdx(weekendCursor, block)
            if (chosenOrderIdx != null) {
                blockAssignments[idx] = dutyOrder[chosenOrderIdx].id
                weekendCursor = (chosenOrderIdx + 1) % dutyOrder.size
            }
        }

        // =========================================================================
        // STAGE 2: Regular Weekdays (Sun-Wed) continuing seamlessly from `initialCursorState`
        // Uses `dutyOrder` as all-time sequence + One-Day Temporary Swap + Burden-Aware Balancing + Longest-Rest Fallback
        // =========================================================================
        var weekdayCursor = initialCursorState.nextWeekdayCursor.coerceIn(0, dutyOrder.lastIndex)
        val deferredQueue = initialCursorState.deferredQueue
            .filter { it in eligibleIds }
            .toMutableList()

        val allWeekdayIndices = blocks.indices.filter { !blocks[it].isWeekend }
        for (idx in allWeekdayIndices) {
            val block = blocks[idx]
            val availableToday = dutyOrder.filter { isPersonAvailableForBlock(it.id, block) }
            val availableIdsToday = availableToday.map { it.id }.toSet()

            val idealRestGap = when {
                availableToday.size >= 4 -> 2
                availableToday.size == 3 -> 1
                else -> 1
            }

            fun hasSchedulingConflict(personId: Long): Boolean {
                val (minGap, closeToWeekend) = analyzeRestProximity(personId, idx)
                if (minGap <= 0) return true
                if (closeToWeekend && minGap < 2) return true
                return minGap < idealRestGap
            }

            // Fixed/locked/frozen day: honor assigned person while accurately updating cursor & deferredQueue
            if (blockFixed[idx]) {
                val fixedPid = blockAssignments[idx]
                if (fixedPid != null && fixedPid in eligibleIds) {
                    if (anchorEditedWeekday != null && anchorEditedWeekday in block.days) {
                        deferredQueue.remove(fixedPid)
                        orderIndexById[fixedPid]?.let { editedOrderIdx ->
                            weekdayCursor = (editedOrderIdx + 1) % dutyOrder.size
                        }
                    } else {
                        val wasPayback = fixedPid in deferredQueue && dutyOrder[weekdayCursor].id != fixedPid
                        if (wasPayback) {
                            deferredQueue.remove(fixedPid)
                        } else {
                            for (offset in 0 until dutyOrder.size) {
                                val cand = dutyOrder[(weekdayCursor + offset) % dutyOrder.size]
                                if (cand.id == fixedPid) break
                                if (cand.id in availableIdsToday && hasSchedulingConflict(cand.id)) {
                                    if (cand.id !in deferredQueue) deferredQueue += cand.id
                                }
                            }
                            deferredQueue.remove(fixedPid)
                            orderIndexById[fixedPid]?.let { fixedOrderIdx ->
                                weekdayCursor = (fixedOrderIdx + 1) % dutyOrder.size
                            }
                        }
                    }
                }
                continue
            }

            if (availableToday.isEmpty()) continue

            var chosenPid: Long? = null
            var chosenFromPayback = false

            // 1. Priority payback: check if a previously deferred person is available today and safely rested
            val paybackPid = deferredQueue.firstOrNull { dPid ->
                dPid in availableIdsToday && !hasSchedulingConflict(dPid)
            }
            if (paybackPid != null) {
                chosenPid = paybackPid
                deferredQueue.remove(paybackPid)
                chosenFromPayback = true
            }

            // 2. Normal `dutyOrder` walk starting from `weekdayCursor` with ultra-fair burden balancing:
            //    - Unavailable members are excluded naturally WITHOUT entering `deferredQueue`.
            //    - Available members with a proximity/back-to-back conflict trigger a 1-day temporary swap
            //      (queued for later priority payback) while picking the next safe candidate in `dutyOrder`.
            //    - If the next safe candidate has significantly higher duty load than an equally safe
            //      available peer (e.g. >= +2 month days or >= +3 cumulative days), rebalance cleanly.
            if (chosenPid == null) {
                val safeCandidates = mutableListOf<Personnel>()
                val newlyDeferredBeforeFirstSafe = mutableListOf<Long>()
                var foundFirstSafe = false

                for (offset in 0 until dutyOrder.size) {
                    val candIdx = (weekdayCursor + offset) % dutyOrder.size
                    val cand = dutyOrder[candIdx]
                    if (cand.id !in availableIdsToday) continue

                    if (!hasSchedulingConflict(cand.id)) {
                        safeCandidates += cand
                        foundFirstSafe = true
                    } else if (!foundFirstSafe) {
                        newlyDeferredBeforeFirstSafe += cand.id
                    }
                }

                if (safeCandidates.isNotEmpty()) {
                    val firstSafe = safeCandidates.first()
                    val minSafeMonthWeekdays = safeCandidates.minOf { countAssignedWeekdaysInMonth(it.id) }
                    val minSafePriorDays = safeCandidates.minOf { priorTotalDaysByPerson[it.id] ?: 0 }
                    val minSafeCumulativeDays = safeCandidates.minOf { cumulativeDaysCount(it.id) }
                    val firstSafePriorDays = priorTotalDaysByPerson[firstSafe.id] ?: 0

                    val hasHistoricalCatchupDeficit = firstSafePriorDays >= minSafePriorDays + 5 &&
                        cumulativeDaysCount(firstSafe.id) >= minSafeCumulativeDays + 3
                    val hasMonthWeekdayImbalance = countAssignedWeekdaysInMonth(firstSafe.id) >= minSafeMonthWeekdays + 2

                    chosenPid = when {
                        hasHistoricalCatchupDeficit -> {
                            safeCandidates.minWithOrNull(
                                compareBy<Personnel> { cumulativeDaysCount(it.id) }
                                    .thenBy { countAssignedWeekdaysInMonth(it.id) }
                                    .thenBy { ((orderIndexById[it.id] ?: 0) - weekdayCursor + dutyOrder.size) % dutyOrder.size }
                            )?.id ?: firstSafe.id
                        }
                        hasMonthWeekdayImbalance -> {
                            safeCandidates.firstOrNull { cand ->
                                countAssignedWeekdaysInMonth(cand.id) <= minSafeMonthWeekdays + 1 &&
                                    cumulativeDaysCount(cand.id) <= minSafeCumulativeDays + 2
                            }?.id ?: safeCandidates.minWithOrNull(
                                compareBy<Personnel> { countAssignedWeekdaysInMonth(it.id) }
                                    .thenBy { cumulativeDaysCount(it.id) }
                            )?.id ?: firstSafe.id
                        }
                        else -> firstSafe.id
                    }

                    // Queue only those actually skipped due to proximity conflicts before the chosen candidate
                    if (chosenPid == firstSafe.id) {
                        newlyDeferredBeforeFirstSafe.forEach { dId ->
                            if (dId !in deferredQueue) deferredQueue += dId
                        }
                    } else {
                        for (offset in 0 until dutyOrder.size) {
                            val cand = dutyOrder[(weekdayCursor + offset) % dutyOrder.size]
                            if (cand.id == chosenPid) break
                            if (cand.id in availableIdsToday && hasSchedulingConflict(cand.id) && cand.id !in deferredQueue) {
                                deferredQueue += cand.id
                            }
                        }
                    }
                }
            }

            // 3. Edge-case Fallback Rule (الحماية ضد الحالات الحدية):
            //    No available candidate met the ideal rest gap -> pick the available candidate with the
            //    longest rest period & lowest cumulative burden since their last shift (never back-to-back if any non-consecutive exists).
            if (chosenPid == null) {
                val fallbackWinner = availableToday.maxWithOrNull(
                    compareBy<Personnel> { p ->
                        val (minGap, closeToWk) = analyzeRestProximity(p.id, idx)
                        when {
                            minGap >= 1 && !closeToWk -> 2
                            minGap >= 1 -> 1
                            else -> 0
                        }
                    }.thenBy { p ->
                        analyzeRestProximity(p.id, idx).first
                    }.thenByDescending { p ->
                        countAssignedWeekdaysInMonth(p.id)
                    }.thenByDescending { p ->
                        cumulativeDaysCount(p.id)
                    }.thenBy { p ->
                        elapsedDaysSinceLastShiftBefore(p.id, block.startMillis)
                    }.thenByDescending { p ->
                        val idxInOrder = orderIndexById[p.id] ?: 0
                        (idxInOrder - weekdayCursor + dutyOrder.size) % dutyOrder.size
                    }
                )
                chosenPid = fallbackWinner?.id
            }

            if (chosenPid != null) {
                blockAssignments[idx] = chosenPid
                deferredQueue.remove(chosenPid)
                if (!chosenFromPayback || dutyOrder[weekdayCursor].id == chosenPid) {
                    orderIndexById[chosenPid]?.let { chosenOrderIdx ->
                        weekdayCursor = (chosenOrderIdx + 1) % dutyOrder.size
                    }
                }
            }
        }

        // Convert assigned blocks into persisted PermanenceAssignment rows
        val now = System.currentTimeMillis()
        val result = mutableListOf<PermanenceAssignment>()
        for (i in blocks.indices) {
            val block = blocks[i]
            val pid = blockAssignments[i] ?: continue
            val isLocked = blockLocked[i]
            for (k in block.days.indices) {
                val dayNum = block.days[k]
                val dMillis = block.dayMillisList[k]
                val dayCal = Calendar.getInstance().apply { timeInMillis = dMillis }
                val lockedRow = lockedByDay[dayNum]
                val frozenRow = frozenElapsedByDay[dayNum]
                val existingId = existingMonthAssignments.firstOrNull { it.dayOfMonth == dayNum }?.id ?: 0L
                val existingDayLock = lockedRow?.isLocked ?: frozenRow?.isLocked ?: isLocked
                val effectivePid = lockedRow?.personnelId ?: frozenRow?.personnelId ?: pid

                result += PermanenceAssignment(
                    id = existingId,
                    yearMonth = yearMonth,
                    dayOfMonth = dayNum,
                    dateMillis = dMillis,
                    dayOfWeek = dayCal.get(Calendar.DAY_OF_WEEK),
                    isWeekendDay = block.isWeekend,
                    weekendGroupId = block.weekendGroupId,
                    personnelId = effectivePid,
                    isLocked = existingDayLock,
                    updatedAtMillis = now
                )
            }
        }

        val outgoingCursor = MonthChainCursorState(
            nextWeekendCursor = weekendCursor,
            nextWeekdayCursor = weekdayCursor,
            deferredQueue = deferredQueue.toList()
        )
        return result.sortedBy { it.dayOfMonth } to outgoingCursor
    }

    private fun computeOutgoingCursorState(
        blocks: List<DutyBlock>,
        blockAssignments: Array<Long?>,
        eligible: List<Personnel>,
        availableDaysSetByPerson: Map<Long, Set<Int>>,
        allLeaves: List<LeaveRecord>,
        todayStart: Long,
        prevMonthTail: List<PermanenceAssignment>,
        initialCursorState: MonthChainCursorState
    ): MonthChainCursorState {
        if (eligible.isEmpty()) return initialCursorState
        val dutyOrder = eligible
        val eligibleIds = dutyOrder.map { it.id }.toSet()
        val eligibleById = dutyOrder.associateBy { it.id }
        val orderIndexById = dutyOrder.withIndex().associate { (index, p) -> p.id to index }

        fun restGapBetweenMillis(aStart: Long, aEnd: Long, bStart: Long, bEnd: Long): Int {
            return if (aEnd < bStart) {
                ((bStart - aEnd + DAY_MS / 2) / DAY_MS).toInt() - 1
            } else if (bEnd < aStart) {
                ((aStart - bEnd + DAY_MS / 2) / DAY_MS).toInt() - 1
            } else {
                -1
            }
        }

        fun analyzeRestProximity(personId: Long, targetIdx: Int): Pair<Int, Boolean> {
            val target = blocks[targetIdx]
            var bestMinGap = 999
            var closeToWeekend = false

            prevMonthTail.forEach { prev ->
                if (prev.personnelId == personId) {
                    val gap = restGapBetweenMillis(prev.dateMillis, prev.dateMillis, target.startMillis, target.endMillis)
                    if (gap < bestMinGap) bestMinGap = gap
                    if (prev.isWeekendDay && gap <= 2) closeToWeekend = true
                }
            }

            for (i in blocks.indices) {
                if (i == targetIdx || blockAssignments[i] != personId) continue
                val other = blocks[i]
                val gap = restGapBetweenMillis(other.startMillis, other.endMillis, target.startMillis, target.endMillis)
                if (gap < bestMinGap) bestMinGap = gap
                if (other.isWeekend && gap <= 2) closeToWeekend = true
            }

            return bestMinGap to closeToWeekend
        }

        fun isPersonAvailableForWeekendReplay(personId: Long, block: DutyBlock): Boolean {
            val daySet = availableDaysSetByPerson[personId] ?: return false
            return block.days.all { it in daySet }
        }

        fun isPersonAlsoAvailableNextMonthReplay(personId: Long, block: DutyBlock): Boolean {
            if (block.lookaheadNextMonthMillis.isEmpty()) return true
            val person = eligibleById[personId] ?: return false
            return block.lookaheadNextMonthMillis.all { nm ->
                !isOnLeaveOnDay(person, nm, allLeaves, todayStart)
            }
        }

        fun advanceNaturalWeekendCursor(startCursor: Int, block: DutyBlock): Int {
            for (offset in 0 until dutyOrder.size) {
                val candIdx = (startCursor + offset) % dutyOrder.size
                val cand = dutyOrder[candIdx]
                if (isPersonAvailableForWeekendReplay(cand.id, block) && isPersonAlsoAvailableNextMonthReplay(cand.id, block)) {
                    return (candIdx + 1) % dutyOrder.size
                }
            }
            for (offset in 0 until dutyOrder.size) {
                val candIdx = (startCursor + offset) % dutyOrder.size
                val cand = dutyOrder[candIdx]
                if (isPersonAvailableForWeekendReplay(cand.id, block)) {
                    return (candIdx + 1) % dutyOrder.size
                }
            }
            return startCursor
        }

        var weekendCursor = initialCursorState.nextWeekendCursor.coerceIn(0, dutyOrder.lastIndex)
        for (i in blocks.indices) {
            val block = blocks[i]
            if (!block.isWeekend) continue
            val pid = blockAssignments[i] ?: continue
            // Strict Duty Order Rule: cross-month carry continues prior Thu without consuming a turn,
            // and new weekend blocks advance cursor strictly by natural Duty Order turn regardless of swaps/locks.
            if (block.isPartialCarryFromPrevMonth &&
                block.carryCandidatePersonnelId != null &&
                pid == block.carryCandidatePersonnelId
            ) {
                continue
            }
            weekendCursor = advanceNaturalWeekendCursor(weekendCursor, block)
        }

        var weekdayCursor = initialCursorState.nextWeekdayCursor.coerceIn(0, dutyOrder.lastIndex)
        val deferredQueue = initialCursorState.deferredQueue.filter { it in eligibleIds }.toMutableList()

        for (idx in blocks.indices) {
            val block = blocks[idx]
            if (block.isWeekend) continue
            val pid = blockAssignments[idx] ?: continue
            if (pid !in eligibleIds) continue

            val availableIdsToday = dutyOrder
                .filter { p -> block.days.all { d -> d in (availableDaysSetByPerson[p.id] ?: emptySet()) } }
                .map { it.id }
                .toSet()

            val idealRestGap = when {
                availableIdsToday.size >= 4 -> 2
                availableIdsToday.size == 3 -> 1
                else -> 1
            }

            fun hasConflict(personId: Long): Boolean {
                val (minGap, closeToWeekend) = analyzeRestProximity(personId, idx)
                if (minGap <= 0) return true
                if (closeToWeekend && minGap < 2) return true
                return minGap < idealRestGap
            }

            val wasPayback = pid in deferredQueue && dutyOrder[weekdayCursor].id != pid
            if (wasPayback) {
                deferredQueue.remove(pid)
            } else {
                for (offset in 0 until dutyOrder.size) {
                    val cand = dutyOrder[(weekdayCursor + offset) % dutyOrder.size]
                    if (cand.id == pid) break
                    if (cand.id in availableIdsToday && hasConflict(cand.id)) {
                        if (cand.id !in deferredQueue) deferredQueue += cand.id
                    }
                }
                deferredQueue.remove(pid)
                orderIndexById[pid]?.let { chosenOrderIdx ->
                    weekdayCursor = (chosenOrderIdx + 1) % dutyOrder.size
                }
            }
        }

        return MonthChainCursorState(
            nextWeekendCursor = weekendCursor,
            nextWeekdayCursor = weekdayCursor,
            deferredQueue = deferredQueue.toList()
        )
    }

    /**
     * Evaluates a month's saved/current schedule against live personnel & leave data, producing
     * rich KPIs, conflict detection, per-person fairness metrics, and rest-gap indicators.
     */
    fun evaluateMonth(
        yearMonth: String,
        monthAssignments: List<PermanenceAssignment>,
        allPersonnel: List<Personnel>,
        allLeaves: List<LeaveRecord>,
        historicalAssignments: List<PermanenceAssignment>,
        todayMillis: Long = System.currentTimeMillis(),
        customOrderIds: List<Long> = emptyList()
    ): PermanenceMonthSummary {
        val (year, monthZeroBased) = parseYearMonth(yearMonth)
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val monthStartMillis = Personnel.toStartOfDay(cal.timeInMillis)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val monthEndMillis = Personnel.toStartOfDay(monthStartMillis + (daysInMonth - 1L) * DAY_MS)
        val todayStart = Personnel.toStartOfDay(todayMillis)

        val filteredEligible = allPersonnel.filter { isEligibleForPermanence(it) }
        val eligible = if (customOrderIds.isNotEmpty()) {
            sortEligibleByCustomOrder(filteredEligible, customOrderIds)
        } else {
            filteredEligible.sortedWith(
                compareBy<Personnel> {
                    when (classifyEligibleRank(it.rank)) {
                        PermanenceRankCategory.MASTER_CORPORAL -> 0
                        PermanenceRankCategory.CORPORAL -> 1
                        PermanenceRankCategory.SOLDIER -> 2
                        null -> 3
                    }
                }.thenBy { it.fullName }
            )
        }
        val eligibleById = eligible.associateBy { it.id }
        val assignmentByDay = monthAssignments.associateBy { it.dayOfMonth }

        // Prior month tail for Day 1..3 rest-gap continuity
        val priorHistory = historicalAssignments.filter { it.dateMillis < monthStartMillis }
        val prevMonthTail = priorHistory.filter { it.dateMillis >= monthStartMillis - 10 * DAY_MS }

        // Track last duty day index (in continuous day numbers relative to monthStartMillis) per person
        val lastShiftEndDayOffset = mutableMapOf<Long, Int>()
        prevMonthTail.sortedBy { it.dateMillis }.forEach { prev ->
            val offset = ((prev.dateMillis - monthStartMillis) / DAY_MS).toInt()
            lastShiftEndDayOffset[prev.personnelId] = offset
        }

        val dayEvaluations = mutableListOf<PermanenceDayEvaluation>()
        val conflicts = mutableListOf<PermanenceScheduleConflict>()
        val minGapByPerson = mutableMapOf<Long, Int>()

        // Group contiguous days of same person into blocks to avoid measuring gap=0 inside Thu-Fri-Sat!
        var activeBlockPid: Long? = null
        var activeBlockWeekendGroup: String? = null

        for (d in 1..daysInMonth) {
            val dMillis = Personnel.toStartOfDay(monthStartMillis + (d - 1L) * DAY_MS + DAY_MS / 2)
            val dCal = Calendar.getInstance().apply { timeInMillis = dMillis }
            val dow = dCal.get(Calendar.DAY_OF_WEEK)
            val isWeekend = isWeekendDayOfWeek(dow)
            val weekendGroupId = if (isWeekend) computeWeekendGroupId(dMillis) else ""
            val assignment = assignmentByDay[d]
            val person = assignment?.let { eligibleById[it.personnelId] }

            val conflictingLeave = if (person != null) {
                findConflictingLeaveForDay(person, dMillis, allLeaves, todayStart)
                    ?: if (!person.isReturnedToDuty && person.startDateMillis > 0L && person.returnDateMillis > 0L &&
                        isOnLeaveOnDay(person, dMillis, allLeaves, todayStart)
                    ) {
                        LeaveRecord(
                            personnelId = person.id,
                            personnelName = person.fullName,
                            personnelNameLatin = person.fullNameLatin,
                            rank = person.rank,
                            registrationNumber = person.registrationNumber,
                            leaveType = person.leaveType,
                            startDateMillis = person.startDateMillis,
                            returnDateMillis = person.returnDateMillis,
                            durationDays = person.totalLeaveDays
                        )
                    } else null
            } else null

            val hasConflict = if (person != null) {
                conflictingLeave != null || isOnLeaveOnDay(person, dMillis, allLeaves, todayStart)
            } else {
                assignment != null // assigned person was deleted or promoted out of eligible ranks
            }

            if (hasConflict && person != null) {
                conflicts += PermanenceScheduleConflict(
                    dayOfMonth = d,
                    dateMillis = dMillis,
                    personnel = person,
                    isWeekendDay = isWeekend,
                    conflictingLeave = conflictingLeave
                )
            }

            val dayOffset = d - 1
            var gapFromPrev: Int? = null
            if (person != null) {
                val sameWeekendBlockContinuation = isWeekend &&
                    activeBlockPid == person.id &&
                    activeBlockWeekendGroup == weekendGroupId &&
                    weekendGroupId.isNotBlank()

                if (!sameWeekendBlockContinuation) {
                    val prevEndOffset = lastShiftEndDayOffset[person.id]
                    if (prevEndOffset != null) {
                        val gap = (dayOffset - prevEndOffset - 1).coerceAtLeast(0)
                        gapFromPrev = gap
                        val currentMin = minGapByPerson[person.id]
                        if (currentMin == null || gap < currentMin) {
                            minGapByPerson[person.id] = gap
                        }
                    }
                    activeBlockPid = person.id
                    activeBlockWeekendGroup = if (isWeekend) weekendGroupId else null
                }
                lastShiftEndDayOffset[person.id] = dayOffset
            } else {
                activeBlockPid = null
                activeBlockWeekendGroup = null
            }

            val upcomingDepartureForAssigned = person?.let {
                Personnel.findUpcomingScheduledLeaves(it, allLeaves, todayStart).firstOrNull()
            }

            dayEvaluations += PermanenceDayEvaluation(
                dayOfMonth = d,
                dateMillis = dMillis,
                dayOfWeek = dow,
                isWeekendDay = isWeekend,
                weekendGroupId = weekendGroupId,
                assignment = assignment,
                assignedPersonnel = person,
                restGapFromPreviousShiftDays = gapFromPrev,
                hasLeaveConflict = hasConflict,
                conflictingLeave = conflictingLeave,
                assignedMemberUpcomingDeparture = upcomingDepartureForAssigned
            )
        }

        // Availability & quotas
        val availCountByPerson = eligible.associate { p ->
            var count = 0
            for (d in 1..daysInMonth) {
                val dMillis = Personnel.toStartOfDay(monthStartMillis + (d - 1L) * DAY_MS + DAY_MS / 2)
                if (!isOnLeaveOnDay(p, dMillis, allLeaves, todayStart)) count++
            }
            p.id to count
        }
        val totalAvailSum = availCountByPerson.values.sum().coerceAtLeast(1)

        val rosterStats = eligible.map { p ->
            val availDays = availCountByPerson[p.id] ?: 0
            val availability = when {
                availDays == 0 -> PermanenceRosterAvailability.ON_LEAVE_FULL_MONTH
                availDays < daysInMonth -> PermanenceRosterAvailability.PARTIAL_LEAVE
                else -> PermanenceRosterAvailability.AVAILABLE_ALL_MONTH
            }
            val leaveWindow = findActiveOrUpcomingLeaveWindow(p, monthStartMillis, monthEndMillis, allLeaves, todayStart)
            val nextUpcomingDeparture = Personnel.findUpcomingScheduledLeaves(p, allLeaves, todayStart).firstOrNull()
            val personDays = dayEvaluations.filter { it.assignedPersonnel?.id == p.id }
            val weekdayCount = personDays.count { !it.isWeekendDay }
            val weekendDaysCount = personDays.count { it.isWeekendDay }
            val weekendBlocksCount = personDays.filter { it.isWeekendDay }
                .map { it.weekendGroupId.ifBlank { it.dayOfMonth.toString() } }
                .distinct()
                .size
            val totalDays = personDays.size
            val fairTarget = daysInMonth.toDouble() * availDays.toDouble() / totalAvailSum.toDouble()

            val histForPerson = priorHistory.filter { it.personnelId == p.id }
            val histDays = histForPerson.size
            val histWeekends = histForPerson.filter { it.isWeekendDay }
                .map { it.weekendGroupId.ifBlank { it.dateMillis.toString() } }
                .distinct()
                .size

            PermanenceRosterMemberStat(
                personnel = p,
                rankCategory = classifyEligibleRank(p.rank) ?: PermanenceRankCategory.SOLDIER,
                availability = availability,
                activeLeaveStartMillis = leaveWindow?.first,
                activeLeaveReturnMillis = leaveWindow?.second,
                availableDaysInMonth = availDays,
                weekdayCount = weekdayCount,
                weekendDaysCount = weekendDaysCount,
                weekendBlocksCount = weekendBlocksCount,
                totalDaysCount = totalDays,
                fairTargetDays = fairTarget,
                minRestGapDays = minGapByPerson[p.id],
                cumulativeHistoricalDays = histDays + totalDays,
                cumulativeHistoricalWeekends = histWeekends + weekendBlocksCount,
                upcomingDepartureStartMillis = nextUpcomingDeparture?.startDateMillis,
                upcomingDepartureReturnMillis = nextUpcomingDeparture?.returnDateMillis,
                upcomingDepartureLeaveType = nextUpcomingDeparture?.leaveType
            )
        }

        val activeRoster = rosterStats.filter { it.availableDaysInMonth > 0 }
        val fullyPresentRoster = rosterStats.filter { it.availability == PermanenceRosterAvailability.AVAILABLE_ALL_MONTH }
        val spreadPool = if (fullyPresentRoster.isNotEmpty()) fullyPresentRoster else activeRoster
        val fairnessSpread = if (spreadPool.isNotEmpty()) {
            (spreadPool.maxOf { it.totalDaysCount } - spreadPool.minOf { it.totalDaysCount }).coerceAtLeast(0)
        } else 0

        val fairnessPct = if (activeRoster.isEmpty() || monthAssignments.isEmpty()) {
            0
        } else {
            val avgErr = activeRoster.sumOf { abs(it.totalDaysCount - it.fairTargetDays) } / activeRoster.size
            (100.0 - avgErr * 28.0).toInt().coerceIn(0, 100)
        }

        val totalWeekendBlocks = dayEvaluations.filter { it.isWeekendDay }
            .map { it.weekendGroupId }
            .distinct()
            .size

        val globalMinGap = minGapByPerson.values.minOrNull()

        return PermanenceMonthSummary(
            yearMonth = yearMonth,
            year = year,
            monthZeroBased = monthZeroBased,
            daysInMonth = daysInMonth,
            totalAssignedDays = dayEvaluations.count { it.assignedPersonnel != null },
            totalWeekendBlocks = totalWeekendBlocks,
            eligiblePersonnelCount = eligible.size,
            availableThisMonthCount = activeRoster.size,
            onLeaveCount = rosterStats.count { it.availability != PermanenceRosterAvailability.AVAILABLE_ALL_MONTH },
            fairnessSpreadDays = fairnessSpread,
            fairnessPercentage = fairnessPct,
            minRestGapAcrossRoster = globalMinGap,
            dayEvaluations = dayEvaluations,
            rosterStats = rosterStats,
            conflicts = conflicts,
            isBeforeStartMonth = isBeforeStartMonth(yearMonth),
            isArchivedMonth = isArchivedMonth(yearMonth, todayMillis)
        )
    }
}
