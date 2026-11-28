package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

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
     * Generates an ultra-fair monthly Permanence du bureau schedule:
     * 1. Eligible ranks strictly limited to Soldier (جندي), Corporal (عريف), Master Corporal (عريف أول).
     * 2. Follows [customOrderIds] (or default ID order) across BOTH weekends and weekdays.
     * 3. Weekends (Thu+Fri+Sat): 1 person per week strictly in rotation order ("كل سمانة واحد بالترتيب"),
     *    never swapped or reordered out of sequence.
     * 4. Programmed leaves exclude the person only during [start, return) — never deleted from roster;
     *    re-enters automatically upon returning.
     * 5. Weekdays follow the defined order while avoiding close clustering (e.g. Tue before Thu-Fri-Sat)
     *    and optimizing fairness via weekday-only swaps.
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
        val priorHistory = historicalAssignments.filter { it.dateMillis < monthStartMillis }
        val prevMonthTail = priorHistory.filter { it.dateMillis >= monthStartMillis - 4 * DAY_MS }

        val blocks = buildMonthBlocks(year, monthZeroBased, prevMonthTail)
        val eligibleIds = eligible.map { it.id }.toSet()
        val eligibleById = eligible.associateBy { it.id }

        // Precompute daily availability per eligible person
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

        val activePool = eligible.filter { (availableDaysSetByPerson[it.id]?.size ?: 0) > 0 }
        if (activePool.isEmpty()) return emptyList()
        val orderIndexById = activePool.withIndex().associate { (index, p) -> p.id to index }

        // Precompute block availability
        fun isPersonAvailableForBlock(personId: Long, block: DutyBlock): Boolean {
            val daySet = availableDaysSetByPerson[personId] ?: return false
            if (!block.days.all { it in daySet }) return false
            return true
        }

        fun isPersonAlsoAvailableNextMonth(personId: Long, block: DutyBlock): Boolean {
            if (block.lookaheadNextMonthMillis.isEmpty()) return true
            val person = eligibleById[personId] ?: return false
            return block.lookaheadNextMonthMillis.all { nm ->
                !isOnLeaveOnDay(person, nm, allLeaves, todayStart)
            }
        }

        // Historical cumulative counts (to ensure cross-month fairness)
        val histTotalDays = mutableMapOf<Long, Int>()
        val histWeekendBlocks = mutableMapOf<Long, Int>()
        val histLastDutyMillis = mutableMapOf<Long, Long>()
        val priorMonthCount = priorHistory.map { it.yearMonth }.distinct().size.coerceAtLeast(1)

        priorHistory.groupBy { it.personnelId }.forEach { (pid, list) ->
            if (pid in eligibleIds) {
                histTotalDays[pid] = list.size
                val wkCount = list.filter { it.isWeekendDay }
                    .map { it.weekendGroupId.ifBlank { it.dateMillis.toString() } }
                    .distinct()
                    .size
                histWeekendBlocks[pid] = wkCount
                histLastDutyMillis[pid] = list.maxOf { it.dateMillis }
            }
        }

        val avgHistDays = if (activePool.isNotEmpty()) {
            activePool.sumOf { histTotalDays[it.id] ?: 0 }.toDouble() / activePool.size
        } else 0.0
        val avgHistWeekends = if (activePool.isNotEmpty()) {
            activePool.sumOf { histWeekendBlocks[it.id] ?: 0 }.toDouble() / activePool.size
        } else 0.0

        // Fair proportional targets for THIS month based on days present
        val totalAvailableSum = activePool.sumOf { availableDaysSetByPerson[it.id]?.size ?: 0 }
            .coerceAtLeast(1)
        val fairDaysTarget = activePool.associate { p ->
            val avail = availableDaysSetByPerson[p.id]?.size ?: 0
            p.id to (daysInMonth.toDouble() * avail.toDouble() / totalAvailableSum.toDouble())
        }

        val weekendBlocks = blocks.filter { it.isWeekend }
        val availWeekendCounts = activePool.associate { p ->
            p.id to weekendBlocks.count { isPersonAvailableForBlock(p.id, it) }
        }
        val totalAvailWeekendsSum = availWeekendCounts.values.sum().coerceAtLeast(1)
        val fairWeekendsTarget = activePool.associate { p ->
            p.id to (weekendBlocks.size.toDouble() * (availWeekendCounts[p.id] ?: 0).toDouble() / totalAvailWeekendsSum.toDouble())
        }

        // Map existing locked assignments
        val lockedByDay = if (preserveLocked) {
            existingMonthAssignments
                .filter { it.isLocked && it.personnelId in eligibleIds }
                .associateBy { it.dayOfMonth }
        } else emptyMap()

        val blockAssignments = arrayOfNulls<Long>(blocks.size)
        val blockLocked = BooleanArray(blocks.size)

        // Apply locked days first (preserving Thu-Fri-Sat unity if any day of a weekend is locked)
        for (i in blocks.indices) {
            val block = blocks[i]
            val lockedDay = block.days.firstNotNullOfOrNull { d -> lockedByDay[d] }
            if (lockedDay != null) {
                blockAssignments[i] = lockedDay.personnelId
                blockLocked[i] = true
            }
        }

        // Helper: collect all occupied day millis intervals (prior month tail + assigned blocks) for rest calculation
        fun restGapBetweenMillis(aStart: Long, aEnd: Long, bStart: Long, bEnd: Long): Int {
            return if (aEnd < bStart) {
                ((bStart - aEnd) / DAY_MS).toInt() - 1
            } else if (bEnd < aStart) {
                ((aStart - bEnd) / DAY_MS).toInt() - 1
            } else {
                -1
            }
        }

        fun minRestGapForCandidate(personId: Long, targetIdx: Int): Int {
            val target = blocks[targetIdx]
            var bestMinGap = 999

            // Check prior month's tail days so Dec 1 doesn't clash with Nov 28-30
            prevMonthTail.filter { it.personnelId == personId }.forEach { prev ->
                val gap = restGapBetweenMillis(prev.dateMillis, prev.dateMillis, target.startMillis, target.endMillis)
                if (gap < bestMinGap) bestMinGap = gap
            }

            for (i in blocks.indices) {
                if (i == targetIdx || blockAssignments[i] != personId) continue
                val other = blocks[i]
                val gap = restGapBetweenMillis(other.startMillis, other.endMillis, target.startMillis, target.endMillis)
                if (gap < bestMinGap) bestMinGap = gap
            }
            return bestMinGap
        }

        // Helper: current assigned day & weekend counts
        fun countAssignedDays(personId: Long): Int {
            var sum = 0
            for (i in blocks.indices) {
                if (blockAssignments[i] == personId) sum += blocks[i].length
            }
            return sum
        }

        fun countAssignedWeekends(personId: Long): Int {
            var sum = 0
            for (i in blocks.indices) {
                if (blocks[i].isWeekend && blockAssignments[i] == personId) sum++
            }
            return sum
        }

        // =========================================================================
        // STAGE 1: Assign Weekend Blocks (Thu+Fri+Sat) strictly IN ORDER, one per week
        // Rule: "في ايام نهاية الاسبوع خلي ماتبدلش بين الافراد خليهم بالترتيب كل سمانة واحد"
        // Rule: "لكن في ايام نهاية الاسبوع لاتعكس بين الافراد ابدا"
        // =========================================================================
        val lastPriorWeekendPid = priorHistory
            .filter { it.isWeekendDay }
            .sortedWith(compareBy<PermanenceAssignment> { it.dateMillis }.thenBy { it.dayOfMonth })
            .lastOrNull()
            ?.personnelId
        var weekendCursor = if (lastPriorWeekendPid != null && orderIndexById.containsKey(lastPriorWeekendPid)) {
            ((orderIndexById[lastPriorWeekendPid] ?: 0) + 1) % activePool.size
        } else {
            0
        }

        val weekendIndices = blocks.indices.filter { blocks[it].isWeekend }
        for (idx in weekendIndices) {
            val block = blocks[idx]

            // Respect manually locked weekend assignments while keeping rotation pointer advancing cleanly
            if (blockLocked[idx]) {
                val lockedPid = blockAssignments[idx]
                if (lockedPid != null) {
                    orderIndexById[lockedPid]?.let { lockedIdx ->
                        weekendCursor = (lockedIdx + 1) % activePool.size
                    }
                }
                continue
            }

            // 1. Honor cross-month Thursday -> Friday/Saturday continuity when available
            val carryId = block.carryCandidatePersonnelId
            if (carryId != null && carryId in eligibleIds && isPersonAvailableForBlock(carryId, block)) {
                blockAssignments[idx] = carryId
                orderIndexById[carryId]?.let { carryOrderIdx ->
                    weekendCursor = (carryOrderIdx + 1) % activePool.size
                }
                continue
            }

            // 2. Pick the next available person strictly in cyclic rotation order
            var chosenPid: Long? = null
            var chosenOrderIdx = weekendCursor
            for (offset in 0 until activePool.size) {
                val candidateIdx = (weekendCursor + offset) % activePool.size
                val candidate = activePool[candidateIdx]
                if (isPersonAvailableForBlock(candidate.id, block)) {
                    chosenPid = candidate.id
                    chosenOrderIdx = candidateIdx
                    break
                }
            }

            if (chosenPid != null) {
                blockAssignments[idx] = chosenPid
                weekendCursor = (chosenOrderIdx + 1) % activePool.size
            }
        }

        // =========================================================================
        // STAGE 2: Assign Regular Weekdays (Sun, Mon, Tue, Wed) based on the same order
        // while strongly avoiding close clusters (no Tue before Thu-Fri-Sat weekend!)
        // =========================================================================
        val lastPriorWeekdayPid = priorHistory
            .filter { !it.isWeekendDay }
            .sortedWith(compareBy<PermanenceAssignment> { it.dateMillis }.thenBy { it.dayOfMonth })
            .lastOrNull()
            ?.personnelId
        var weekdayCursor = if (lastPriorWeekdayPid != null && orderIndexById.containsKey(lastPriorWeekdayPid)) {
            ((orderIndexById[lastPriorWeekdayPid] ?: 0) + 1) % activePool.size
        } else {
            0
        }

        val unlockedWeekdayIndices = blocks.indices.filter { !blocks[it].isWeekend && !blockLocked[it] }
        for (idx in unlockedWeekdayIndices) {
            val block = blocks[idx]
            val candidates = activePool.filter { isPersonAvailableForBlock(it.id, block) }
            if (candidates.isEmpty()) continue

            val scored = candidates.map { person ->
                val pid = person.id
                val curDays = countAssignedDays(pid)
                val targetDays = (fairDaysTarget[pid] ?: 1.0).coerceAtLeast(0.5)
                val histDaySurplus = (histTotalDays[pid] ?: 0) - avgHistDays

                val minGap = minRestGapForCandidate(pid, idx)
                val nearWeekend = blocks.indices.any { bIdx ->
                    blocks[bIdx].isWeekend &&
                        blockAssignments[bIdx] == pid &&
                        restGapBetweenMillis(blocks[bIdx].startMillis, blocks[bIdx].endMillis, block.startMillis, block.endMillis) <= 2
                }

                // Strong spacing penalty: NEVER Tue before Thu-Fri-Sat (gap=1) or close clusters!
                val spacingPenalty = when {
                    minGap <= 0 -> 800_000.0
                    minGap == 1 && nearWeekend -> 450_000.0
                    minGap == 1 -> 150_000.0
                    minGap == 2 && nearWeekend -> 85_000.0
                    minGap == 2 -> 16_000.0
                    minGap == 3 -> 2_500.0
                    else -> max(0, 6 - minGap) * 180.0
                }

                val orderIdx = orderIndexById[pid] ?: 0
                val cyclicStep = (orderIdx - weekdayCursor + activePool.size) % activePool.size
                val orderPenalty = cyclicStep * 4_000.0

                val dayBalanceScore = ((curDays + 1 + 0.25 * histDaySurplus) - targetDays) * 5_500.0
                val returnGrace = if (isExactReturnDay(person, block.startMillis, allLeaves)) 450.0 else 0.0
                val spreadBonus = -min(minGap, 10) * 110.0

                val totalScore = spacingPenalty + orderPenalty + dayBalanceScore + returnGrace + spreadBonus
                Triple(pid, orderIdx, totalScore)
            }

            val winner = scored.minByOrNull { it.third }
            if (winner != null) {
                blockAssignments[idx] = winner.first
                weekdayCursor = (winner.second + 1) % activePool.size
            }
        }

        // =========================================================================
        // STAGE 3: Global Pairwise Swap Optimization — WEEKDAYS ONLY!
        // Rule: "اذا تطلب الامر اعكس بين شخصين لتحقيق العدل"
        // Rule: "لكن في ايام نهاية الاسبوع لاتعكس بين الافراد ابدا"
        // =========================================================================
        val swappableWeekdayIndices = blocks.indices.filter { !blocks[it].isWeekend && !blockLocked[it] }

        fun evaluateGlobalScheduleLoss(): Double {
            val dayCounts = mutableMapOf<Long, Int>()
            val shiftIntervalsByPerson = mutableMapOf<Long, MutableList<Triple<Long, Long, Boolean>>>()

            activePool.forEach { p ->
                dayCounts[p.id] = 0
                shiftIntervalsByPerson[p.id] = mutableListOf()
            }

            // Include prior month tail so Dec 1-3 spacing is optimized seamlessly
            prevMonthTail.forEach { prev ->
                if (prev.personnelId in eligibleIds) {
                    shiftIntervalsByPerson.getOrPut(prev.personnelId) { mutableListOf() }
                        .add(Triple(prev.dateMillis, prev.dateMillis, prev.isWeekendDay))
                }
            }

            var unassignedPenalty = 0.0
            for (i in blocks.indices) {
                val pid = blockAssignments[i]
                if (pid == null) {
                    unassignedPenalty += 2_000_000.0
                } else {
                    dayCounts[pid] = (dayCounts[pid] ?: 0) + blocks[i].length
                    shiftIntervalsByPerson.getOrPut(pid) { mutableListOf() }
                        .add(Triple(blocks[i].startMillis, blocks[i].endMillis, blocks[i].isWeekend))
                }
            }

            // 1. Fairness loss: minimize variance & max-min spread relative to availability-weighted quota
            var fairnessLoss = 0.0
            val deviations = activePool.map { p ->
                val actual = (dayCounts[p.id] ?: 0).toDouble()
                val target = fairDaysTarget[p.id] ?: 0.0
                val histAdj = 0.22 * ((histTotalDays[p.id] ?: 0) - avgHistDays) / priorMonthCount.toDouble()
                (actual + histAdj) - target
            }
            for (dev in deviations) {
                fairnessLoss += dev * dev * 18_000.0
            }
            if (deviations.isNotEmpty()) {
                val spread = (deviations.max() - deviations.min())
                fairnessLoss += spread * spread * 28_000.0
            }

            // 2. Spacing & anti-clumping loss across every person's shifts
            var spacingLoss = 0.0
            var returnGraceLoss = 0.0
            for (p in activePool) {
                val shifts = shiftIntervalsByPerson[p.id]?.sortedBy { it.first } ?: continue
                val availSpanDays = (availableDaysSetByPerson[p.id]?.size ?: daysInMonth).toDouble()
                val shiftCount = shifts.count { it.first >= monthStartMillis }.coerceAtLeast(1)
                val idealStride = (availSpanDays / shiftCount.toDouble()).coerceAtLeast(2.0)

                for (k in 0 until shifts.size - 1) {
                    val s1 = shifts[k]
                    val s2 = shifts[k + 1]
                    // Ignore pairs entirely in previous month
                    if (s2.second < monthStartMillis) continue
                    val gap = ((s2.first - s1.second) / DAY_MS).toInt() - 1
                    val touchesWeekend = s1.third || s2.third

                    spacingLoss += when {
                        gap <= 0 -> 1_200_000.0
                        gap == 1 && touchesWeekend -> 450_000.0
                        gap == 1 -> 150_000.0
                        gap == 2 && touchesWeekend -> 95_000.0
                        gap == 2 -> 22_000.0
                        gap == 3 && touchesWeekend -> 12_000.0
                        gap == 3 -> 3_200.0
                        else -> 0.0
                    }

                    // Even-spread encouragement: reward uniform spacing across the month
                    val center1 = (s1.first + s1.second) / 2.0
                    val center2 = (s2.first + s2.second) / 2.0
                    val centerDistDays = (center2 - center1) / DAY_MS.toDouble()
                    if (centerDistDays < idealStride * 0.65) {
                        val deficit = (idealStride * 0.65) - centerDistDays
                        spacingLoss += deficit * deficit * 650.0
                    }
                }
            }

            var orderFlowLoss = 0.0
            if (activePool.size >= 2) {
                var prevWdOrderIdx: Int? = null
                for (i in blocks.indices) {
                    if (blocks[i].isWeekend) continue
                    val pid = blockAssignments[i] ?: continue
                    val curIdx = orderIndexById[pid] ?: continue
                    if (prevWdOrderIdx != null) {
                        val step = (curIdx - prevWdOrderIdx + activePool.size) % activePool.size
                        orderFlowLoss += when {
                            step == 1 -> 0.0
                            step == 0 -> 800.0
                            step <= activePool.size / 2 -> (step - 1) * 180.0
                            else -> 650.0
                        }
                    }
                    prevWdOrderIdx = curIdx
                }
            }

            for (i in blocks.indices) {
                val pid = blockAssignments[i] ?: continue
                val p = eligibleById[pid] ?: continue
                if (!blocks[i].isWeekend && isExactReturnDay(p, blocks[i].startMillis, allLeaves)) {
                    returnGraceLoss += 350.0
                }
            }

            return unassignedPenalty + fairnessLoss + spacingLoss + orderFlowLoss + returnGraceLoss
        }

        if (swappableWeekdayIndices.isNotEmpty() && activePool.size >= 2) {
            var currentLoss = evaluateGlobalScheduleLoss()
            var improved = true
            var iterations = 0

            while (improved && iterations < 120) {
                improved = false
                iterations++

                // A. Try pairwise swaps between two unlocked weekdays ("اعكس بين شخصين")
                for (a in 0 until swappableWeekdayIndices.size) {
                    val idxA = swappableWeekdayIndices[a]
                    val pidA = blockAssignments[idxA] ?: continue
                    val blockA = blocks[idxA]

                    for (b in a + 1 until swappableWeekdayIndices.size) {
                        val idxB = swappableWeekdayIndices[b]
                        val pidB = blockAssignments[idxB] ?: continue
                        if (pidA == pidB) continue
                        val blockB = blocks[idxB]

                        if (!isPersonAvailableForBlock(pidB, blockA) ||
                            !isPersonAvailableForBlock(pidA, blockB)
                        ) continue

                        blockAssignments[idxA] = pidB
                        blockAssignments[idxB] = pidA
                        val nextLoss = evaluateGlobalScheduleLoss()
                        if (nextLoss + 0.01 < currentLoss) {
                            currentLoss = nextLoss
                            improved = true
                            break
                        } else {
                            blockAssignments[idxA] = pidA
                            blockAssignments[idxB] = pidB
                        }
                    }
                    if (improved) break
                }

                if (improved) continue

                // B. Try single-weekday reassignment to a fairer/more-rested colleague
                for (idx in swappableWeekdayIndices) {
                    val block = blocks[idx]
                    val oldPid = blockAssignments[idx]
                    var bestNewPid = oldPid
                    for (candidate in activePool) {
                        if (candidate.id == oldPid) continue
                        if (!isPersonAvailableForBlock(candidate.id, block)) continue
                        blockAssignments[idx] = candidate.id
                        val nextLoss = evaluateGlobalScheduleLoss()
                        if (nextLoss + 0.01 < currentLoss) {
                            currentLoss = nextLoss
                            bestNewPid = candidate.id
                            improved = true
                        }
                    }
                    blockAssignments[idx] = bestNewPid
                    if (improved) break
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
