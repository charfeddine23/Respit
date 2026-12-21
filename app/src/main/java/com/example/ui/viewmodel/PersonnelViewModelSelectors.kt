package com.example.ui

import com.example.data.DutyReferenceInfo
import com.example.data.LastShortLeaveInfo
import com.example.data.LeaveRecord
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.formatRank
import com.example.data.formatWilaya
import com.example.util.AppLanguage
import java.util.Locale

internal fun applyLocalPinOverrides(
    list: List<Personnel>,
    pinMap: Map<Long, Long>,
    role: AppAccessRole
): List<Personnel> {
    val isUser = role == AppAccessRole.USER
    return list.map { p ->
        val overrideTs = pinMap[p.id]
        val effectivePinned: Boolean
        val effectivePinnedAt: Long
        if (isUser) {
            effectivePinned = (overrideTs ?: 0L) > 0L
            effectivePinnedAt = if (effectivePinned) (overrideTs ?: 0L) else 0L
        } else {
            if (overrideTs != null) {
                effectivePinned = overrideTs > 0L
                effectivePinnedAt = if (effectivePinned) overrideTs else 0L
            } else {
                effectivePinned = p.isPinned
                effectivePinnedAt = if (p.isPinned) p.pinnedAtMillis else 0L
            }
        }
        if (p.isPinned == effectivePinned && p.pinnedAtMillis == effectivePinnedAt) {
            p
        } else {
            p.copy(isPinned = effectivePinned, pinnedAtMillis = effectivePinnedAt)
        }
    }
}

internal fun computeDutyReferenceMap(
    personnelList: List<Personnel>,
    leavesList: List<LeaveRecord>,
    nowMillis: Long = System.currentTimeMillis()
): Map<Long, DutyReferenceInfo> = personnelList.associate { p ->
    p.id to p.computeDutyReferenceInfo(leavesList, nowMillis)
}

internal fun computeLastShortLeaveMap(
    personnelList: List<Personnel>,
    leavesList: List<LeaveRecord>,
    dayStart: Long
): Map<Long, LastShortLeaveInfo> = buildMap {
    personnelList.forEach { p ->
        p.computeLastShortLeaveInfo(leavesList, dayStart)?.let { info ->
            put(p.id, info)
        }
    }
}

internal fun computeUpcomingScheduledLeavesMap(
    personnelList: List<Personnel>,
    leavesList: List<LeaveRecord>,
    nowMillis: Long = System.currentTimeMillis()
): Map<Long, List<LeaveRecord>> = buildMap {
    personnelList.forEach { p ->
        val upcoming = Personnel.findUpcomingScheduledLeaves(p, leavesList, nowMillis)
        if (upcoming.isNotEmpty()) {
            put(p.id, upcoming)
        }
    }
}

internal fun computeFilteredPersonnel(
    personnelList: List<Personnel>,
    leavesList: List<LeaveRecord>,
    params: FilterParams,
    dayStart: Long
): List<Personnel> {
    var list = personnelList

    val q = params.query.trim().lowercase(Locale.getDefault())
    if (q.isNotEmpty()) {
        list = list.filter {
            it.fullName.lowercase(Locale.getDefault()).contains(q) ||
                it.fullNameLatin.lowercase(Locale.getDefault()).contains(q) ||
                it.registrationNumber.lowercase(Locale.getDefault()).contains(q) ||
                it.rank.lowercase(Locale.getDefault()).contains(q) ||
                formatRank(it.rank, params.lang).lowercase(Locale.getDefault()).contains(q) ||
                it.wilaya.lowercase(Locale.getDefault()).contains(q) ||
                formatWilaya(it.wilaya, params.lang, includeCode = true).lowercase(Locale.getDefault()).contains(q)
        }
    }

    if (params.rank != "ALL") {
        list = list.filter { it.rank == params.rank }
    }

    if (params.status != "ALL") {
        list = if (params.status == "ELIGIBLE") {
            list.filter {
                it.effectiveStatus(leavesList, dayStart) == LeaveStatus.ON_DUTY &&
                    it.isEligibleForLeave(params.threshold, leavesList, dayStart)
            }
        } else if (params.status == "SCHEDULED_FUTURE") {
            list.filter { p ->
                p.status == LeaveStatus.UPCOMING ||
                    Personnel.findUpcomingScheduledLeaves(p, leavesList, dayStart).isNotEmpty()
            }
        } else {
            list.filter { it.effectiveStatus(leavesList, dayStart).name == params.status }
        }
    }

    return sortPersonnelPinnedFirstImpl(list, params.sort, params.lang)
}

internal fun computeDashboardStats(
    list: List<Personnel>,
    leavesList: List<LeaveRecord>,
    threshold: Int,
    dayStart: Long
): DashboardStats {
    var atHome = 0
    var returningToday = 0
    var overdue = 0
    var onDuty = 0
    var upcoming = 0
    var eligible = 0
    var scheduledUpcoming = 0

    list.forEach { p ->
        val effective = p.effectiveStatus(leavesList, dayStart)
        if (p.status == LeaveStatus.UPCOMING ||
            Personnel.findUpcomingScheduledLeaves(p, leavesList, dayStart).isNotEmpty()
        ) {
            scheduledUpcoming++
        }
        when (effective) {
            LeaveStatus.AT_HOME -> atHome++
            LeaveStatus.RETURNING_TODAY -> returningToday++
            LeaveStatus.OVERDUE -> overdue++
            LeaveStatus.ON_DUTY -> {
                onDuty++
                if (p.isEligibleForLeave(threshold, leavesList, dayStart)) {
                    eligible++
                }
            }
            LeaveStatus.UPCOMING -> upcoming++
        }
    }

    return DashboardStats(
        total = list.size,
        atHome = atHome,
        returningToday = returningToday,
        overdue = overdue,
        onDuty = onDuty,
        upcoming = upcoming,
        eligible = eligible,
        scheduledUpcoming = scheduledUpcoming
    )
}

internal fun sortPersonnelPinnedFirstImpl(
    list: List<Personnel>,
    sort: SortOption,
    lang: AppLanguage = AppLanguage.ARABIC
): List<Personnel> {
    val pinFirstComparator = compareByDescending<Personnel> { it.isPinned }
        .thenByDescending { if (it.isPinned) it.pinnedAtMillis else 0L }

    val secondaryComparator: Comparator<Personnel> = when (sort) {
        SortOption.RETURN_SOON -> compareBy<Personnel> {
            when (it.status) {
                LeaveStatus.RETURNING_TODAY -> 0
                LeaveStatus.AT_HOME -> 1
                LeaveStatus.OVERDUE -> 2
                LeaveStatus.UPCOMING -> 3
                LeaveStatus.ON_DUTY -> 4
            }
        }.thenBy { it.returnDateMillis }

        SortOption.OVERDUE_FIRST -> compareBy<Personnel> {
            when (it.status) {
                LeaveStatus.OVERDUE -> 0
                LeaveStatus.RETURNING_TODAY -> 1
                LeaveStatus.AT_HOME -> 2
                LeaveStatus.UPCOMING -> 3
                LeaveStatus.ON_DUTY -> 4
            }
        }.thenByDescending { it.daysOverdue }

        SortOption.START_DESC -> compareByDescending { it.startDateMillis }
        SortOption.NAME_ASC -> compareBy { it.getLocalizedName(lang) }
        SortOption.REG_ASC -> compareBy { it.registrationNumber }
    }

    return list.sortedWith(pinFirstComparator.thenComparing(secondaryComparator))
}

internal fun formatCsvCellImpl(value: String): String {
    val normalized = value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
    val firstChar = normalized.firstOrNull()
    val firstNonWhitespace = normalized.trimStart(' ', '\t').firstOrNull()
    val needsNeutralize = (firstChar != null && firstChar in charArrayOf('=', '+', '-', '@', '\t', '\r')) ||
        (firstNonWhitespace != null && firstNonWhitespace in charArrayOf('=', '+', '-', '@'))
    val safeValue = if (needsNeutralize) "'$normalized" else normalized
    return "\"${safeValue.replace("\"", "\"\"")}\""
}
