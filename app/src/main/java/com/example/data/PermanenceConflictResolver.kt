package com.example.data

import java.util.Calendar
import kotlin.math.abs

internal fun reprogramFromManualEditImpl(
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
    if (PermanenceScheduler.isBeforeStartMonth(editedYearMonth)) return emptyList()
    val eligible = PermanenceScheduler.sortEligibleByCustomOrder(
        eligible = allPersonnel.filter { PermanenceScheduler.isEligibleForPermanence(it) },
        customOrderIds = customOrderIds
    )
    if (eligible.isEmpty()) return emptyList()

    val futureChain = targetFutureMonths
        .filter {
            !PermanenceScheduler.isBeforeStartMonth(it) &&
                PermanenceScheduler.compareYearMonths(it, editedYearMonth) > 0
        }
        .distinct()
        .sortedWith { a, b -> PermanenceScheduler.compareYearMonths(a, b) }
    val maxTargetYm = futureChain.lastOrNull() ?: editedYearMonth

    val historyByMonth = historicalAssignments.groupBy { it.yearMonth }
    val allChainMonths = PermanenceScheduler.monthsBetweenInclusive(
        PermanenceScheduler.PERMANENCE_START_YEAR_MONTH,
        maxTargetYm
    )
    val accumulatedHistory = mutableListOf<PermanenceAssignment>()
    var cursorState = MonthChainCursorState()
    val updates = mutableListOf<PermanenceReprogramUpdate>()

    for (ym in allChainMonths) {
        val cmp = PermanenceScheduler.compareYearMonths(ym, editedYearMonth)
        if (cmp < 0) {
            val savedForYm = historyByMonth[ym].orEmpty()
            val (ymRows, nextCursor) = PermanenceScheduler.simulateOrReplayMonth(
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
            val (updatedEdited, nextCursor) = PermanenceScheduler.simulateOrReplayMonth(
                yearMonth = ym,
                eligible = eligible,
                allLeaves = allLeaves,
                existingMonthAssignments = savedEdited,
                priorHistory = accumulatedHistory,
                initialCursorState = cursorState,
                preserveLocked = true,
                replayExistingOnly = PermanenceScheduler.isArchivedMonth(ym, todayMillis) && savedEdited.isNotEmpty(),
                todayMillis = todayMillis,
                freezeThroughDayInclusive = editedBlockEndDay,
                anchorEditedWeekday = anchorEditedWeekday,
                preserveExistingWeekends = true,
                freezeElapsedBeforeToday = true
            )
            accumulatedHistory += updatedEdited
            cursorState = nextCursor
            if (updatedEdited.isNotEmpty() && !PermanenceScheduler.isArchivedMonth(ym, todayMillis)) {
                updates += PermanenceReprogramUpdate(ym, updatedEdited)
            }
        } else {
            val savedFuture = historyByMonth[ym].orEmpty()
            val (updatedFuture, nextCursor) = PermanenceScheduler.simulateOrReplayMonth(
                yearMonth = ym,
                eligible = eligible,
                allLeaves = allLeaves,
                existingMonthAssignments = savedFuture,
                priorHistory = accumulatedHistory,
                initialCursorState = cursorState,
                preserveLocked = true,
                replayExistingOnly = PermanenceScheduler.isArchivedMonth(ym, todayMillis) && savedFuture.isNotEmpty(),
                todayMillis = todayMillis,
                freezeThroughDayInclusive = 0,
                anchorEditedWeekday = null,
                preserveExistingWeekends = true,
                freezeElapsedBeforeToday = true
            )
            accumulatedHistory += updatedFuture
            cursorState = nextCursor
            if (updatedFuture.isNotEmpty() && !PermanenceScheduler.isArchivedMonth(ym, todayMillis)) {
                updates += PermanenceReprogramUpdate(ym, updatedFuture)
            }
        }
    }

    return updates
}

internal fun resolveUnlockedWeekdayConflictsImpl(
    yearMonth: String,
    existingMonthAssignments: List<PermanenceAssignment>,
    allPersonnel: List<Personnel>,
    allLeaves: List<LeaveRecord>,
    historicalAssignments: List<PermanenceAssignment> = emptyList(),
    todayMillis: Long = System.currentTimeMillis(),
    customOrderIds: List<Long> = emptyList()
): List<PermanenceAssignment>? {
    if (PermanenceScheduler.isBeforeStartMonth(yearMonth) || existingMonthAssignments.isEmpty()) return null

    val (year, monthZeroBased) = PermanenceScheduler.parseYearMonth(yearMonth)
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

    val eligible = PermanenceScheduler.sortEligibleByCustomOrder(
        eligible = allPersonnel.filter { PermanenceScheduler.isEligibleForPermanence(it) },
        customOrderIds = customOrderIds
    )
    val eligibleById = eligible.associateBy { it.id }
    val orderIndexById = eligible.withIndex().associate { (index, p) -> p.id to index }

    val priorBeforeMonth = historicalAssignments
        .filter { it.dateMillis < monthStartMillis }
        .sortedWith(compareBy<PermanenceAssignment> { it.dateMillis }.thenBy { it.dayOfMonth })
    val prevMonthTail = priorBeforeMonth.filter { it.dateMillis >= monthStartMillis - 10 * PermanenceScheduler.DAY_MS }
    val priorTotalDaysByPerson = priorBeforeMonth.groupingBy { it.personnelId }.eachCount()

    val workingByDay = existingMonthAssignments.associateBy { it.dayOfMonth }.toMutableMap()
    val daysToResolve = mutableListOf<Int>()
    val dayMeta = HashMap<Int, Pair<Long, Int>>(daysInMonth)

    for (d in 1..daysInMonth) {
        val dMillis = Personnel.toStartOfDay(
            monthStartMillis + (d - 1L) * PermanenceScheduler.DAY_MS + PermanenceScheduler.DAY_MS / 2
        )
        val dCal = Calendar.getInstance().apply { timeInMillis = dMillis }
        val dow = dCal.get(Calendar.DAY_OF_WEEK)
        dayMeta[d] = dMillis to dow

        // Archived or completed past days (< todayStart) NEVER change
        val existingRow = workingByDay[d]
        if (dMillis < todayStart ||
            PermanenceScheduler.isArchivedDay(dMillis, PermanenceScheduler.isWeekendDayOfWeek(dow), todayStart) ||
            (existingRow != null && PermanenceScheduler.isArchivedAssignment(existingRow, todayStart))
        ) {
            continue
        }

        // Weekend days are manual-only -> NEVER auto-modify
        if (PermanenceScheduler.isWeekendDayOfWeek(dow)) continue

        // Locked weekdays -> NEVER auto-modify until lock is removed manually
        if (existingRow != null && existingRow.isLocked) continue

        if (existingRow != null) {
            val person = eligibleById[existingRow.personnelId]
            val needsRemoval = person == null || PermanenceScheduler.isOnLeaveOnDay(person, dMillis, allLeaves, todayStart)
            if (needsRemoval) {
                workingByDay.remove(d)
                daysToResolve += d
            }
        } else {
            // Fill previously unassigned unlocked weekdays once an eligible member becomes available
            if (eligible.any { !PermanenceScheduler.isOnLeaveOnDay(it, dMillis, allLeaves, todayStart) }) {
                daysToResolve += d
            }
        }
    }

    if (daysToResolve.isEmpty()) return null

    fun restGapDays(aMillis: Long, bMillis: Long): Int {
        val a = Personnel.toStartOfDay(aMillis)
        val b = Personnel.toStartOfDay(bMillis)
        return ((abs(a - b) + PermanenceScheduler.DAY_MS / 2) / PermanenceScheduler.DAY_MS).toInt() - 1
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
            ((targetMillis - latestMillis + PermanenceScheduler.DAY_MS / 2) / PermanenceScheduler.DAY_MS)
                .toInt()
                .coerceAtLeast(0)
        }
    }

    val now = System.currentTimeMillis()
    for (d in daysToResolve) {
        val (dMillis, dow) = dayMeta[d] ?: continue
        val availableToday = eligible.filter { !PermanenceScheduler.isOnLeaveOnDay(it, dMillis, allLeaves, todayStart) }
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
