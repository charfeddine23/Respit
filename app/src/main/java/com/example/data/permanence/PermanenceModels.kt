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

internal data class DutyBlock(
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

internal data class MonthChainCursorState(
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
