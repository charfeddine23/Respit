package com.example.ui

import com.example.data.AppNotification
import com.example.data.LeaveRecord
import com.example.data.LeaveStatus
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.data.formatLeaveType
import com.example.data.formatRank
import com.example.util.AppLanguage
import com.example.util.LeaveNotificationHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object NotificationCenterBuilder {

    fun buildNotifications(
        allPersonnel: List<Personnel>,
        allLeaves: List<LeaveRecord>,
        permanenceAssignments: List<PermanenceAssignment>,
        pinnedIds: Set<String>,
        dismissedIds: Set<String>,
        role: AppAccessRole,
        selectedUserPersonnelId: Long,
        dutyThresholdDays: Int,
        lang: AppLanguage,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AppNotification> {
        val scopedPersonnel = if (role == AppAccessRole.USER) {
            if (selectedUserPersonnelId > 0L) allPersonnel.filter { it.id == selectedUserPersonnelId } else emptyList()
        } else {
            allPersonnel
        }
        val personnelById = scopedPersonnel.associateBy { it.id }

        val result = mutableListOf<AppNotification>()
        val today = Personnel.toStartOfDay(nowMillis)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        // 1. Leave-based alerts
        scopedPersonnel.forEach { p ->
            val hasValidDates = p.startDateMillis > 0L && p.returnDateMillis > 0L
            val startDay = if (hasValidDates) Personnel.toStartOfDay(p.startDateMillis) else 0L
            val returnDay = if (hasValidDates) Personnel.toStartOfDay(p.returnDateMillis) else 0L
            val daysUntilStart = if (hasValidDates) Personnel.signedDaysBetween(today, startDay) else Long.MIN_VALUE
            val daysUntilReturn = if (hasValidDates) Personnel.signedDaysBetween(today, returnDay) else Long.MIN_VALUE
            val localizedRank = formatRank(p.rank, lang)
            val localizedLeaveType = formatLeaveType(p.leaveType, lang)
            val displayName = p.getLocalizedName(lang)

            if (!p.isReturnedToDuty && p.status == LeaveStatus.RETURNING_TODAY) {
                val notifId = "ret_today_${p.id}"
                if (notifId !in dismissedIds) {
                    val title = when (lang) {
                        AppLanguage.TAMAZIGHT -> "Tuɣalin ɣer umahil ass-a"
                        AppLanguage.FRENCH -> "Retour de congé aujourd'hui"
                        AppLanguage.ENGLISH -> "Returning to Duty Today"
                        else -> "موعد الدخول واستئناف العمل اليوم"
                    }
                    val msg = when (lang) {
                        AppLanguage.TAMAZIGHT -> "$localizedRank $displayName ad yuɣal ɣer umahil ass-a (${sdf.format(Date(p.returnDateMillis))})."
                        AppLanguage.FRENCH -> "$localizedRank $displayName doit reprendre le service aujourd'hui (${sdf.format(Date(p.returnDateMillis))})."
                        AppLanguage.ENGLISH -> "$localizedRank $displayName is scheduled to resume duty today (${sdf.format(Date(p.returnDateMillis))})."
                        else -> "على $localizedRank: $displayName، الالتحاق واستئناف الخدمة اليوم (${sdf.format(Date(p.returnDateMillis))}) بعد إجازة مدتها (${p.totalLeaveDays}) يوم"
                    }
                    result.add(
                        AppNotification(
                            id = notifId,
                            title = title,
                            message = msg,
                            timestamp = p.returnDateMillis,
                            personnelId = p.id,
                            type = "RETURNING_TODAY",
                            isPinned = notifId in pinnedIds,
                            formattedDate = sdf.format(Date(p.returnDateMillis)),
                            occurrenceKey = LeaveNotificationHelper.buildOccurrenceKey("RETURNING_TODAY", p.id, p.returnDateMillis)
                        )
                    )
                }
            }

            if (!p.isReturnedToDuty && p.status == LeaveStatus.OVERDUE) {
                val notifId = "overdue_${p.id}"
                if (notifId !in dismissedIds) {
                    val title = when (lang) {
                        AppLanguage.TAMAZIGHT -> "Aɛeṭṭel deg tuɣalin ɣer umahil"
                        AppLanguage.FRENCH -> "Retard de reprise de service"
                        AppLanguage.ENGLISH -> "Overdue Return to Duty"
                        else -> "تنبيه: تأخر عن موعد الدخول"
                    }
                    val msg = when (lang) {
                        AppLanguage.TAMAZIGHT -> "$localizedRank $displayName yezri azemz n tuɣalin (${p.getCountdownText(lang)})."
                        AppLanguage.FRENCH -> "$localizedRank $displayName a dépassé la date de retour (${p.getCountdownText(lang)})."
                        AppLanguage.ENGLISH -> "$localizedRank $displayName is overdue for duty return (${p.getCountdownText(lang)})."
                        else -> "تأخر $localizedRank: $displayName، عن موعد الدخول المقرر (${sdf.format(Date(p.returnDateMillis))}) بـ (${p.daysOverdue}) يوم"
                    }
                    result.add(
                        AppNotification(
                            id = notifId,
                            title = title,
                            message = msg,
                            timestamp = p.returnDateMillis,
                            personnelId = p.id,
                            type = "OVERDUE",
                            isPinned = notifId in pinnedIds,
                            formattedDate = sdf.format(Date(p.returnDateMillis)),
                            occurrenceKey = LeaveNotificationHelper.buildOccurrenceKey("OVERDUE", p.id, p.returnDateMillis)
                        )
                    )
                }
            }

            if (hasValidDates && !p.isReturnedToDuty && daysUntilReturn in 1..2) {
                val notifId = "appr_ret_${p.id}"
                if (notifId !in dismissedIds) {
                    val title = when (lang) {
                        AppLanguage.TAMAZIGHT -> "Tuɣalin ɣer umahil teqreb-d"
                        AppLanguage.FRENCH -> "Retour de congé imminent"
                        AppLanguage.ENGLISH -> "Duty Return Approaching"
                        else -> "اقتراب موعد استئناف الخدمة"
                    }
                    val msg = when (lang) {
                        AppLanguage.TAMAZIGHT -> "Yeqqim-d $daysUntilReturn n wass/wussan i $localizedRank $displayName (${sdf.format(Date(p.returnDateMillis))})."
                        AppLanguage.FRENCH -> "Il reste $daysUntilReturn jour(s) pour $localizedRank $displayName (${sdf.format(Date(p.returnDateMillis))})."
                        AppLanguage.ENGLISH -> "$daysUntilReturn day(s) remaining for $localizedRank $displayName (${sdf.format(Date(p.returnDateMillis))})."
                        else -> {
                            val timeNotice = if (daysUntilReturn == 1L) "بقي يوم واحد (غداً)" else "بقي يومان (خلال يومين)"
                            "$timeNotice لاستئناف $localizedRank: $displayName، للخدمة بتاريخ (${sdf.format(Date(p.returnDateMillis))})"
                        }
                    }
                    result.add(
                        AppNotification(
                            id = notifId,
                            title = title,
                            message = msg,
                            timestamp = p.returnDateMillis,
                            personnelId = p.id,
                            type = "APPROACHING_RETURN",
                            isPinned = notifId in pinnedIds,
                            formattedDate = sdf.format(Date(p.returnDateMillis)),
                            occurrenceKey = LeaveNotificationHelper.buildOccurrenceKey("APPROACHING_RETURN", p.id, p.returnDateMillis)
                        )
                    )
                }
            }

            var emittedPrimaryStartDay: Long? = null
            if (hasValidDates && !p.isReturnedToDuty && daysUntilStart in 0..2 && today <= startDay) {
                emittedPrimaryStartDay = startDay
                val notifId = "appr_start_${p.id}"
                if (notifId !in dismissedIds) {
                    val title = when (lang) {
                        AppLanguage.TAMAZIGHT -> "Tazwara n yimuras teqreb-d"
                        AppLanguage.FRENCH -> "Départ en congé imminent"
                        AppLanguage.ENGLISH -> "Upcoming Leave"
                        else -> "موعد انطلاق الإجازة"
                    }
                    val msg = when (lang) {
                        AppLanguage.TAMAZIGHT -> "$localizedRank $displayName ad yebdu amuras ass n ${sdf.format(Date(p.startDateMillis))} ($localizedLeaveType)."
                        AppLanguage.FRENCH -> "$localizedRank $displayName commence son congé le ${sdf.format(Date(p.startDateMillis))} ($localizedLeaveType)."
                        AppLanguage.ENGLISH -> "$localizedRank $displayName starts leave on ${sdf.format(Date(p.startDateMillis))} ($localizedLeaveType)."
                        else -> "يستفيد $localizedRank: $displayName، من $localizedLeaveType مدتها (${p.totalLeaveDays}) يوم ابتداءً من (${sdf.format(Date(p.startDateMillis))})"
                    }
                    result.add(
                        AppNotification(
                            id = notifId,
                            title = title,
                            message = msg,
                            timestamp = p.startDateMillis,
                            personnelId = p.id,
                            type = "APPROACHING_START",
                            isPinned = notifId in pinnedIds,
                            formattedDate = sdf.format(Date(p.startDateMillis)),
                            occurrenceKey = LeaveNotificationHelper.buildOccurrenceKey("APPROACHING_START", p.id, p.startDateMillis)
                        )
                    )
                }
            }

            // Future scheduled leaves stored in LeaveRecord (all types including short leaves)
            val scheduledRecordsApproaching = Personnel.findLeavesForPersonnel(p, allLeaves)
                .filter { rec ->
                    val statusLower = rec.statusText.trim().lowercase(Locale.getDefault())
                    val isCompletedStatus = statusLower.contains("مكتملة") ||
                        statusLower.contains("مستأنف") ||
                        statusLower.contains("completed") ||
                        statusLower.contains("returned") ||
                        statusLower.contains("terminé") ||
                        statusLower.contains("repris") ||
                        statusLower.contains("yemmed") ||
                        statusLower.contains("yuɣal")
                    rec.startDateMillis > 0L &&
                        rec.returnDateMillis >= rec.startDateMillis &&
                        !isCompletedStatus
                }
                .filter { rec ->
                    val rStart = Personnel.toStartOfDay(rec.startDateMillis)
                    val delta = Personnel.signedDaysBetween(today, rStart)
                    delta in 0L..2L && emittedPrimaryStartDay != rStart
                }
                .distinctBy { "${Personnel.toStartOfDay(it.startDateMillis)}_${it.leaveType}" }

            scheduledRecordsApproaching.forEach { rec ->
                val rStart = Personnel.toStartOfDay(rec.startDateMillis)
                val rReturn = Personnel.toStartOfDay(rec.returnDateMillis)
                val notifId = "appr_sched_${p.id}_$rStart"
                if (notifId !in dismissedIds) {
                    val recDays = Personnel.inclusiveLeaveDays(rStart, rReturn)
                    val recLeaveType = formatLeaveType(rec.leaveType, lang)
                    val title = when (lang) {
                        AppLanguage.TAMAZIGHT -> "Amuras yettwaheyyan qrib"
                        AppLanguage.FRENCH -> "Congé programmé imminent"
                        AppLanguage.ENGLISH -> "Scheduled Leave Approaching"
                        else -> "موعد انطلاق إجازة مجدولة"
                    }
                    val msg = when (lang) {
                        AppLanguage.TAMAZIGHT -> "$localizedRank $displayName ad yebdu $recLeaveType yettwaheyyan ass n ${sdf.format(Date(rStart))}."
                        AppLanguage.FRENCH -> "$localizedRank $displayName commence un $recLeaveType programmé le ${sdf.format(Date(rStart))}."
                        AppLanguage.ENGLISH -> "$localizedRank $displayName starts scheduled $recLeaveType on ${sdf.format(Date(rStart))}."
                        else -> "إجازة مجدولة: $localizedRank $displayName، يبدأ $recLeaveType مدتها ($recDays) يوم بتاريخ (${sdf.format(Date(rStart))})"
                    }
                    result.add(
                        AppNotification(
                            id = notifId,
                            title = title,
                            message = msg,
                            timestamp = rStart,
                            personnelId = p.id,
                            type = "APPROACHING_START",
                            isPinned = notifId in pinnedIds,
                            formattedDate = sdf.format(Date(rStart)),
                            occurrenceKey = LeaveNotificationHelper.buildOccurrenceKey("APPROACHING_START", p.id, rStart)
                        )
                    )
                }
            }

            val daysServedRef = p.computeDutyReferenceInfo(allLeaves, today).daysSinceReference
            if (p.isReturnedToDuty && daysServedRef >= dutyThresholdDays) {
                val notifId = "eligible_${p.id}"
                if (notifId !in dismissedIds) {
                    val title = when (lang) {
                        AppLanguage.TAMAZIGHT -> "Yuklal amuras amaynut"
                        AppLanguage.FRENCH -> "Éligible au congé"
                        AppLanguage.ENGLISH -> "Eligible for Leave"
                        else -> "استحقاق إجازة جديدة"
                    }
                    val msg = when (lang) {
                        AppLanguage.TAMAZIGHT -> "$localizedRank $displayName yesɛedda $daysServedRef n wussan deg umahil (talast : $dutyThresholdDays n wussan)."
                        AppLanguage.FRENCH -> "$localizedRank $displayName a accompli $daysServedRef jours de service (seuil : $dutyThresholdDays jours)."
                        AppLanguage.ENGLISH -> "$localizedRank $displayName has completed $daysServedRef duty days (threshold: $dutyThresholdDays days)."
                        else -> "قضى $localizedRank: $displayName، مدة $daysServedRef يوم في الخدمة وتجاوز عتبة الاستحقاق ($dutyThresholdDays) يوم"
                    }
                    result.add(
                        AppNotification(
                            id = notifId,
                            title = title,
                            message = msg,
                            timestamp = nowMillis,
                            personnelId = p.id,
                            type = "ELIGIBLE",
                            isPinned = notifId in pinnedIds,
                            formattedDate = sdf.format(Date(nowMillis)),
                            occurrenceKey = LeaveNotificationHelper.buildOccurrenceKey("ELIGIBLE", p.id, nowMillis)
                        )
                    )
                }
            }
        }

        // 2. Permanence Duty Shift Alerts (Today & Tomorrow)
        permanenceAssignments.forEach { assignment ->
            val person = personnelById[assignment.personnelId] ?: return@forEach
            if (person.isDeleted) return@forEach
            val shiftDay = Personnel.toStartOfDay(assignment.dateMillis)
            val daysUntilShift = Personnel.signedDaysBetween(today, shiftDay)
            if (daysUntilShift !in 0L..1L) return@forEach

            val isToday = daysUntilShift == 0L
            val type = if (isToday) "PERMANENCE_TODAY" else "PERMANENCE_TOMORROW"
            val notifId = "perm_${assignment.yearMonth}_${assignment.dayOfMonth}_${assignment.personnelId}"
            if (notifId in dismissedIds) return@forEach

            val localizedRank = formatRank(person.rank, lang)
            val displayName = person.getLocalizedName(lang)
            val dateStr = sdf.format(Date(assignment.dateMillis))

            val title = when {
                isToday && lang == AppLanguage.TAMAZIGHT -> "Taɛessast n tnarit ass-a"
                isToday && lang == AppLanguage.FRENCH -> "Permanence de bureau aujourd'hui"
                isToday && lang == AppLanguage.ENGLISH -> "Office Permanence Today"
                isToday -> "نوبة خفارة المكتب اليوم"
                lang == AppLanguage.TAMAZIGHT -> "Taɛessast n tnarit azekka"
                lang == AppLanguage.FRENCH -> "Permanence de bureau demain"
                lang == AppLanguage.ENGLISH -> "Office Permanence Tomorrow"
                else -> "نوبة خفارة المكتب غداً"
            }

            val msg = when {
                isToday && lang == AppLanguage.TAMAZIGHT -> "$localizedRank $displayName yesɛa taɛessast n tnarit ass-a ($dateStr)."
                isToday && lang == AppLanguage.FRENCH -> "$localizedRank $displayName assure la permanence de bureau aujourd'hui ($dateStr)."
                isToday && lang == AppLanguage.ENGLISH -> "$localizedRank $displayName is assigned office permanence today ($dateStr)."
                isToday -> "المكلّف بخفارة المكتب اليوم ($dateStr): $localizedRank $displayName"
                lang == AppLanguage.TAMAZIGHT -> "$localizedRank $displayName ad iɛess tanarit azekka ($dateStr)."
                lang == AppLanguage.FRENCH -> "$localizedRank $displayName est programmé en permanence demain ($dateStr)."
                lang == AppLanguage.ENGLISH -> "$localizedRank $displayName is scheduled for permanence tomorrow ($dateStr)."
                else -> "تنبيه مسبق: خفارة المكتب غداً ($dateStr) لـ $localizedRank $displayName"
            }

            result.add(
                AppNotification(
                    id = notifId,
                    title = title,
                    message = msg,
                    timestamp = assignment.dateMillis,
                    personnelId = person.id,
                    type = type,
                    isPinned = notifId in pinnedIds,
                    formattedDate = dateStr,
                    occurrenceKey = LeaveNotificationHelper.buildOccurrenceKey(
                        type = type,
                        personnelId = person.id,
                        referenceMillis = assignment.dateMillis,
                        yearMonth = assignment.yearMonth,
                        dayOfMonth = assignment.dayOfMonth
                    )
                )
            )
        }

        return result.sortedWith(
            compareByDescending<AppNotification> { it.isPinned }
                .thenBy {
                    when (it.type) {
                        "OVERDUE" -> 0
                        "PERMANENCE_TODAY" -> 1
                        "RETURNING_TODAY" -> 2
                        "PERMANENCE_TOMORROW" -> 3
                        "APPROACHING_RETURN" -> 4
                        "APPROACHING_START" -> 5
                        "ELIGIBLE" -> 6
                        else -> 7
                    }
                }
                .thenByDescending { it.timestamp }
        )
    }
}
