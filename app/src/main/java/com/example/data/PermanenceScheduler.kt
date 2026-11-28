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
    val cumulativeHistoricalWeekends: Int
)

data class PermanenceScheduleConflict(
    val dayOfMonth: Int,
    val dateMillis: Long,
    val personnel: Personnel,
    val isWeekendDay: Boolean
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
    val hasLeaveConflict: Boolean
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
    val startDay: Int get() = days.first()
    val endDay: Int get() = days.last()
    val startMillis: Long get() = dayMillisList.first()
    val endMillis: Long get() = dayMillisList.last()
    val length: Int get() = days.size
}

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
     * Checks whether [person] is strictly ON LEAVE on [dayStartMillis].
     * Keep rule: programmed leave excludes ONLY [startDay, returnDay); the person is NEVER deleted
     * from permanence and resumes automatically from [returnDay] onward ("حتا يدخل").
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
            val returnDay = Personnel.toStartOfDay(person.returnDateMillis)
            if (day >= startDay && day < returnDay) {
                return true
            }
            // If overdue and still hasn't checked back in as of today, unavailable through today
            if (todayStartMillis > returnDay && day in returnDay..todayStartMillis) {
                return true
            }
        }

        val matchingLeaves = Personnel.findLeavesForPersonnel(person, allLeaves)
        for (leave in matchingLeaves) {
            if (leave.startDateMillis <= 0L || leave.returnDateMillis <= 0L) continue
            val lStart = Personnel.toStartOfDay(leave.startDateMillis)
            val lReturn = Personnel.toStartOfDay(leave.returnDateMillis)
            // If the person already confirmed early return today, do not block future days from today onward
            if (person.isReturnedToDuty && day >= todayStartMillis && lReturn > todayStartMillis) {
                continue
            }
            if (day >= lStart && day < lReturn) {
                return true
            }
        }
        return false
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
                val lrEnd = Personnel.toStartOfDay(lr.returnDateMillis)
                if (!(person.isReturnedToDuty && lrEnd > todayStartMillis)) {
                    windows += ls to lrEnd
                }
            }
        }
        return windows.firstOrNull { (s, e) ->
            e > monthStartMillis && s <= monthEndMillis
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
                    nextMonthDays += Personnel.toStartOfDay(weekendMillis.last() + DAY_MS)
                    nextMonthDays += Personnel.toStartOfDay(weekendMillis.last() + 2 * DAY_MS)
                } else if (lastDow == Calendar.FRIDAY) {
                    nextMonthDays += Personnel.toStartOfDay(weekendMillis.last() + DAY_MS)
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
     * 1. Core `dutyOrder` Scheduling:
     *    - Eligible ranks strictly limited to Soldier (جندي), Corporal (عريف), Master Corporal (عريف أول).
     *    - Weekend blocks (Thu+Fri+Sat) follow `dutyOrder` strictly in sequence, one person per week.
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
        customOrderIds: List<Long> = emptyList()
    ): List<PermanenceAssignment> {
        if (isBeforeStartMonth(yearMonth)) return emptyList()

        val eligible = sortEligibleByCustomOrder(
            eligible = allPersonnel.filter { isEligibleForPermanence(it) },
            customOrderIds = customOrderIds
        )
        if (eligible.isEmpty()) return emptyList()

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

        // Prior historical assignments strictly before this month
        val priorHistory = historicalAssignments
            .filter { it.dateMillis < monthStartMillis }
            .sortedWith(compareBy<PermanenceAssignment> { it.dateMillis }.thenBy { it.dayOfMonth })
        val prevMonthTail = priorHistory.filter { it.dateMillis >= monthStartMillis - 10 * DAY_MS }

        val blocks = buildMonthBlocks(year, monthZeroBased, prevMonthTail)
        val eligibleIds = eligible.map { it.id }.toSet()
        val eligibleById = eligible.associateBy { it.id }

        // Precompute daily availability per eligible person (leave excludes ONLY [startDay, returnDay))
        val availableDaysSetByPerson = eligible.associate { p ->
            val set = HashSet<Int>()
            for (d in 1..daysInMonth) {
                val dMillis = Personnel.toStartOfDay(monthStartMillis + (d - 1L) * DAY_MS)
                if (!isOnLeaveOnDay(p, dMillis, allLeaves, todayStart)) {
                    set += d
                }
            }
            p.id to set
        }

        // Keep full eligible `dutyOrder` sequence; skip unavailable members dynamically on a given day
        if (availableDaysSetByPerson.values.all { it.isEmpty() }) return emptyList()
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

        // Map existing locked assignments first (preserving weekend unity)
        val lockedByDay = if (preserveLocked) {
            existingMonthAssignments
                .filter { it.isLocked && it.personnelId in eligibleIds }
                .associateBy { it.dayOfMonth }
        } else emptyMap()

        val blockAssignments = arrayOfNulls<Long>(blocks.size)
        val blockLocked = BooleanArray(blocks.size)

        for (i in blocks.indices) {
            val block = blocks[i]
            val lockedDay = block.days.firstNotNullOfOrNull { d -> lockedByDay[d] }
            if (lockedDay != null) {
                blockAssignments[i] = lockedDay.personnelId
                blockLocked[i] = true
            }
        }

        fun restGapBetweenMillis(aStart: Long, aEnd: Long, bStart: Long, bEnd: Long): Int {
            return if (aEnd < bStart) {
                ((bStart - aEnd) / DAY_MS).toInt() - 1
            } else if (bEnd < aStart) {
                ((aStart - bEnd) / DAY_MS).toInt() - 1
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

            for (prev in priorHistory) {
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
                ((targetStartMillis - latestEndMillis) / DAY_MS).toInt().coerceAtLeast(0)
            }
        }

        fun countAssignedDaysInMonth(personId: Long): Int {
            var sum = 0
            for (i in blocks.indices) {
                if (blockAssignments[i] == personId) sum += blocks[i].length
            }
            return sum
        }

        // =========================================================================
        // STAGE 1: Weekend Blocks (Thu+Fri+Sat) strictly following `dutyOrder`
        // One person per weekend in exact order; unavailable members are skipped cleanly
        // without swaps. Cross-month Thu -> Fri/Sat continuation stays with same member.
        // =========================================================================
        val lastPriorWeekendPid = priorHistory
            .lastOrNull { it.isWeekendDay }
            ?.personnelId
        var weekendCursor = if (lastPriorWeekendPid != null && orderIndexById.containsKey(lastPriorWeekendPid)) {
            ((orderIndexById[lastPriorWeekendPid] ?: 0) + 1) % dutyOrder.size
        } else {
            0
        }

        val weekendIndices = blocks.indices.filter { blocks[it].isWeekend }
        for (idx in weekendIndices) {
            val block = blocks[idx]

            if (blockLocked[idx]) {
                val lockedPid = blockAssignments[idx]
                if (lockedPid != null) {
                    orderIndexById[lockedPid]?.let { lockedIdx ->
                        weekendCursor = (lockedIdx + 1) % dutyOrder.size
                    }
                }
                continue
            }

            // Cross-month continuity: Friday/Saturday belong to Thursday's assignee from previous month
            val carryId = block.carryCandidatePersonnelId
            if (carryId != null && carryId in eligibleIds && isPersonAvailableForBlock(carryId, block)) {
                blockAssignments[idx] = carryId
                orderIndexById[carryId]?.let { carryOrderIdx ->
                    weekendCursor = (carryOrderIdx + 1) % dutyOrder.size
                }
                continue
            }

            var chosenPid: Long? = null
            var chosenOrderIdx = weekendCursor

            // Prefer candidate available on both this month's weekend days and any next-month spillover days
            for (offset in 0 until dutyOrder.size) {
                val candIdx = (weekendCursor + offset) % dutyOrder.size
                val cand = dutyOrder[candIdx]
                if (isPersonAvailableForBlock(cand.id, block) && isPersonAlsoAvailableNextMonth(cand.id, block)) {
                    chosenPid = cand.id
                    chosenOrderIdx = candIdx
                    break
                }
            }

            // Fallback within month's weekend days if nobody can cover next-month lookahead
            if (chosenPid == null) {
                for (offset in 0 until dutyOrder.size) {
                    val candIdx = (weekendCursor + offset) % dutyOrder.size
                    val cand = dutyOrder[candIdx]
                    if (isPersonAvailableForBlock(cand.id, block)) {
                        chosenPid = cand.id
                        chosenOrderIdx = candIdx
                        break
                    }
                }
            }

            if (chosenPid != null) {
                blockAssignments[idx] = chosenPid
                weekendCursor = (chosenOrderIdx + 1) % dutyOrder.size
            }
        }

        // =========================================================================
        // STAGE 2: Regular Weekdays (Sun-Wed) using `dutyOrder` + One-Day Temporary Swap
        // + Longest-Rest-Period Fallback
        // =========================================================================
        val lastPriorWeekdayPid = priorHistory
            .lastOrNull { !it.isWeekendDay }
            ?.personnelId
        var weekdayCursor = if (lastPriorWeekdayPid != null && orderIndexById.containsKey(lastPriorWeekdayPid)) {
            ((orderIndexById[lastPriorWeekdayPid] ?: 0) + 1) % dutyOrder.size
        } else {
            0
        }

        // FIFO queue of candidates deferred due to a proximity/consecutive-shift conflict (never for leave!)
        val deferredQueue = mutableListOf<Long>()

        val unlockedWeekdayIndices = blocks.indices.filter { !blocks[it].isWeekend && !blockLocked[it] }
        for (idx in unlockedWeekdayIndices) {
            val block = blocks[idx]
            val availableToday = dutyOrder.filter { isPersonAvailableForBlock(it.id, block) }
            if (availableToday.isEmpty()) continue

            val availableIdsToday = availableToday.map { it.id }.toSet()
            val idealRestGap = when {
                availableToday.size >= 4 -> 2
                availableToday.size == 3 -> 1
                else -> 1
            }

            fun hasSchedulingConflict(personId: Long): Boolean {
                val (minGap, closeToWeekend) = analyzeRestProximity(personId, idx)
                // Always prevent back-to-back shifts (gap <= 0) and Tuesday-before / Sunday-Monday-after weekend (gap <= 1 near weekend)
                if (minGap <= 0) return true
                if (closeToWeekend && minGap < 2) return true
                return minGap < idealRestGap
            }

            var chosenPid: Long? = null
            var chosenFromPayback = false

            // 1. Priority payback: check if a previously deferred person is available today and now safely rested
            val paybackPid = deferredQueue.firstOrNull { dPid ->
                dPid in availableIdsToday && !hasSchedulingConflict(dPid)
            }
            if (paybackPid != null) {
                chosenPid = paybackPid
                deferredQueue.remove(paybackPid)
                chosenFromPayback = true
            }

            // 2. Normal `dutyOrder` walk starting from `weekdayCursor`:
            //    - Unavailable members are excluded naturally WITHOUT entering `deferredQueue`.
            //    - Available members with a proximity/back-to-back conflict trigger a 1-day temporary swap
            //      (queued for later priority payback) while picking the next safe candidate in `dutyOrder`.
            if (chosenPid == null) {
                val newlyDeferred = mutableListOf<Long>()
                for (offset in 0 until dutyOrder.size) {
                    val candIdx = (weekdayCursor + offset) % dutyOrder.size
                    val cand = dutyOrder[candIdx]
                    if (cand.id !in availableIdsToday) continue

                    if (!hasSchedulingConflict(cand.id)) {
                        chosenPid = cand.id
                        break
                    } else {
                        newlyDeferred += cand.id
                    }
                }

                if (chosenPid != null) {
                    newlyDeferred.forEach { dId ->
                        if (dId !in deferredQueue) deferredQueue += dId
                    }
                }
            }

            // 3. Edge-case Fallback Rule (الحماية ضد الحالات الحدية):
            //    No available candidate met the ideal rest gap -> pick the available candidate with the
            //    longest rest period since their last shift (never back-to-back if any non-consecutive exists).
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
                    }.thenBy { p ->
                        elapsedDaysSinceLastShiftBefore(p.id, block.startMillis)
                    }.thenByDescending { p ->
                        countAssignedDaysInMonth(p.id)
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
                val existingId = existingMonthAssignments.firstOrNull { it.dayOfMonth == dayNum }?.id ?: 0L
                val existingDayLock = if (preserveLocked) {
                    lockedByDay[dayNum]?.isLocked ?: isLocked
                } else false

                result += PermanenceAssignment(
                    id = existingId,
                    yearMonth = yearMonth,
                    dayOfMonth = dayNum,
                    dateMillis = dMillis,
                    dayOfWeek = dayCal.get(Calendar.DAY_OF_WEEK),
                    isWeekendDay = block.isWeekend,
                    weekendGroupId = block.weekendGroupId,
                    personnelId = pid,
                    isLocked = existingDayLock,
                    updatedAtMillis = now
                )
            }
        }

        return result.sortedBy { it.dayOfMonth }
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
            val dMillis = Personnel.toStartOfDay(monthStartMillis + (d - 1L) * DAY_MS)
            val dCal = Calendar.getInstance().apply { timeInMillis = dMillis }
            val dow = dCal.get(Calendar.DAY_OF_WEEK)
            val isWeekend = isWeekendDayOfWeek(dow)
            val weekendGroupId = if (isWeekend) computeWeekendGroupId(dMillis) else ""
            val assignment = assignmentByDay[d]
            val person = assignment?.let { eligibleById[it.personnelId] }

            val hasConflict = if (person != null) {
                isOnLeaveOnDay(person, dMillis, allLeaves, todayStart)
            } else {
                assignment != null // assigned person was deleted or promoted out of eligible ranks
            }

            if (hasConflict && person != null) {
                conflicts += PermanenceScheduleConflict(
                    dayOfMonth = d,
                    dateMillis = dMillis,
                    personnel = person,
                    isWeekendDay = isWeekend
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

            dayEvaluations += PermanenceDayEvaluation(
                dayOfMonth = d,
                dateMillis = dMillis,
                dayOfWeek = dow,
                isWeekendDay = isWeekend,
                weekendGroupId = weekendGroupId,
                assignment = assignment,
                assignedPersonnel = person,
                restGapFromPreviousShiftDays = gapFromPrev,
                hasLeaveConflict = hasConflict
            )
        }

        // Availability & quotas
        val availCountByPerson = eligible.associate { p ->
            var count = 0
            for (d in 1..daysInMonth) {
                val dMillis = Personnel.toStartOfDay(monthStartMillis + (d - 1L) * DAY_MS)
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
                cumulativeHistoricalWeekends = histWeekends + weekendBlocksCount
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
