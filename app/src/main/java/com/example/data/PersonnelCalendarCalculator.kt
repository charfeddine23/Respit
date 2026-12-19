package com.example.data

import java.util.Calendar

data class CalendarLeaveInterval(
    val record: LeaveRecord,
    val startDay: Long,
    val returnDay: Long,
    val durationDays: Long,
    val isShortLeave: Boolean
) {
    fun containsLeaveDay(dayStart: Long): Boolean {
        return if (startDay == returnDay) {
            dayStart == startDay
        } else {
            dayStart in startDay until returnDay
        }
    }

    fun isReturnDayOnly(dayStart: Long): Boolean {
        return startDay < returnDay && dayStart == returnDay
    }

    /** Inclusive range [startDay, returnDay] used for unified horizontal calendar ribbon rendering. */
    fun containsInclusiveRibbonDay(dayStart: Long): Boolean {
        return dayStart in startDay..returnDay
    }
}

data class CalendarDayEvaluation(
    val targetDayMillis: Long,
    val relativeDaysFromToday: Long,
    val overlappingLeaves: List<CalendarLeaveInterval>,
    val returningLeaves: List<CalendarLeaveInterval>,
    val referenceDateMillis: Long,
    val daysOnDutyAtTarget: Long,
    val thresholdDays: Int,
    val isOnRegularLeaveOnDate: Boolean,
    val isOnShortLeaveOnDate: Boolean,
    val isEligibleOnDate: Boolean,
    val daysRemainingToEligibility: Long,
    val daysOverThreshold: Long,
    val projectedEligibleDateMillis: Long
)

object PersonnelCalendarCalculator {

    fun addDays(dayStartMillis: Long, days: Int): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = Personnel.toStartOfDay(dayStartMillis)
            add(Calendar.DAY_OF_YEAR, days)
        }
        return Personnel.toStartOfDay(cal.timeInMillis)
    }

    fun monthStartMillis(year: Int, monthZeroBased: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun buildLeaveIntervals(
        person: Personnel,
        allLeaves: List<LeaveRecord>
    ): List<CalendarLeaveInterval> {
        val records = Personnel.findLeavesForPersonnel(person, allLeaves)
            .filter { it.startDateMillis > 0L && it.returnDateMillis >= it.startDateMillis }
            .toMutableList()

        if (!person.isReturnedToDuty && person.startDateMillis > 0L && person.returnDateMillis >= person.startDateMillis) {
            val pStart = Personnel.toStartOfDay(person.startDateMillis)
            val pReturn = Personnel.toStartOfDay(person.returnDateMillis)
            val alreadyExists = records.any { rec ->
                Personnel.toStartOfDay(rec.startDateMillis) == pStart &&
                    Personnel.toStartOfDay(rec.returnDateMillis) == pReturn
            }
            if (!alreadyExists) {
                records += LeaveRecord(
                    id = -person.id.coerceAtLeast(1L),
                    personnelId = person.id,
                    personnelName = person.fullName,
                    personnelNameLatin = person.fullNameLatin,
                    rank = person.rank,
                    registrationNumber = person.registrationNumber,
                    leaveType = person.leaveType.ifBlank { "عطلة سنوية" },
                    startDateMillis = pStart,
                    returnDateMillis = pReturn,
                    durationDays = Personnel.inclusiveLeaveDays(pStart, pReturn)
                )
            }
        }

        return records
            .map { rec ->
                val s = Personnel.toStartOfDay(rec.startDateMillis)
                val r = maxOf(s, Personnel.toStartOfDay(rec.returnDateMillis))
                CalendarLeaveInterval(
                    record = rec,
                    startDay = s,
                    returnDay = r,
                    durationDays = rec.durationDays.takeIf { it > 0L } ?: Personnel.inclusiveLeaveDays(s, r),
                    isShortLeave = isShortLeaveType(rec.leaveType)
                )
            }
            .sortedWith(
                compareByDescending<CalendarLeaveInterval> { it.startDay }
                    .thenByDescending { it.record.id > 0L }
                    .thenByDescending { it.returnDay }
                    .thenByDescending { it.record.createdAtMillis }
            )
            .distinctBy { "${it.startDay}|${it.returnDay}|${it.isShortLeave}" }
    }

    fun evaluateDay(
        person: Personnel,
        intervals: List<CalendarLeaveInterval>,
        targetDayMillis: Long,
        thresholdDays: Int,
        todayMillis: Long = System.currentTimeMillis()
    ): CalendarDayEvaluation {
        val targetDay = Personnel.toStartOfDay(targetDayMillis)
        val todayStart = Personnel.toStartOfDay(todayMillis)
        val relativeDays = Personnel.signedDaysBetween(todayStart, targetDay)

        val overlapping = intervals
            .filter { it.containsLeaveDay(targetDay) }
            .sortedBy { it.isShortLeave }
        val returning = intervals.filter { it.isReturnDayOnly(targetDay) }

        val onRegularLeave = overlapping.any { !it.isShortLeave }
        val onShortLeave = overlapping.any { it.isShortLeave }

        val latestNonShortUpToTarget = intervals
            .filter { !it.isShortLeave && it.startDay <= targetDay }
            .maxWithOrNull(
                compareBy<CalendarLeaveInterval> { it.returnDay }
                    .thenBy { it.startDay }
                    .thenBy { it.record.createdAtMillis }
            )

        val refDay: Long
        val daysAccumulated: Long
        if (latestNonShortUpToTarget != null) {
            refDay = latestNonShortUpToTarget.returnDay
            daysAccumulated = if (targetDay < refDay) {
                0L
            } else {
                Personnel.signedDaysBetween(refDay, targetDay).coerceAtLeast(0L)
            }
        } else if (person.returnDateMillis > 0L &&
            !isShortLeaveType(person.leaveType) &&
            (person.startDateMillis <= 0L || Personnel.toStartOfDay(person.startDateMillis) <= targetDay)
        ) {
            refDay = Personnel.toStartOfDay(person.returnDateMillis)
            daysAccumulated = if (targetDay < refDay) {
                0L
            } else {
                Personnel.signedDaysBetween(refDay, targetDay).coerceAtLeast(0L)
            }
        } else {
            val fallback = if (person.addedAtMillis > 0L) person.addedAtMillis else todayStart
            refDay = Personnel.toStartOfDay(fallback)
            daysAccumulated = Personnel.signedDaysBetween(refDay, targetDay).coerceAtLeast(0L)
        }

        val threshold = thresholdDays.coerceAtLeast(1)
        val projectedEligibleDay = addDays(refDay, threshold)
        val isEligible = !onRegularLeave && daysAccumulated >= threshold
        val remaining = if (onRegularLeave) {
            Personnel.signedDaysBetween(targetDay, projectedEligibleDay).coerceAtLeast(0L)
        } else {
            (threshold - daysAccumulated).coerceAtLeast(0L)
        }
        val over = if (isEligible) (daysAccumulated - threshold).coerceAtLeast(0L) else 0L

        return CalendarDayEvaluation(
            targetDayMillis = targetDay,
            relativeDaysFromToday = relativeDays,
            overlappingLeaves = overlapping,
            returningLeaves = returning,
            referenceDateMillis = refDay,
            daysOnDutyAtTarget = daysAccumulated,
            thresholdDays = threshold,
            isOnRegularLeaveOnDate = onRegularLeave,
            isOnShortLeaveOnDate = onShortLeave,
            isEligibleOnDate = isEligible,
            daysRemainingToEligibility = remaining,
            daysOverThreshold = over,
            projectedEligibleDateMillis = projectedEligibleDay
        )
    }
}
