package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs


object PermanenceScheduler {

    internal const val DAY_MS = 86_400_000L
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

    internal fun buildMonthBlocks(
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
    ): PermanenceMonthSummary = evaluateMonthImpl(
        yearMonth = yearMonth,
        monthAssignments = monthAssignments,
        allPersonnel = allPersonnel,
        allLeaves = allLeaves,
        historicalAssignments = historicalAssignments,
        todayMillis = todayMillis,
        customOrderIds = customOrderIds
    )
}
