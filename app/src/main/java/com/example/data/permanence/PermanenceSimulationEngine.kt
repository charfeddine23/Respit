package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs


internal fun PermanenceScheduler.simulateOrReplayMonth(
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

private fun PermanenceScheduler.computeOutgoingCursorState(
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
