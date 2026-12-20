package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs


internal fun PermanenceScheduler.evaluateMonthImpl(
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
