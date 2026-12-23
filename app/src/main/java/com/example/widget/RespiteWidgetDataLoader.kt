package com.example.widget

import android.content.Context
import com.example.data.AppDatabase
import com.example.data.LeaveStatus
import com.example.data.Personnel
import com.example.data.ScheduledLeaveActivator
import com.example.data.SettingsManager
import com.example.data.SettingsProfile
import com.example.data.formatRank
import com.example.ui.components.UserNextPermanenceStatus
import com.example.ui.components.resolveUserNextPermanence
import com.example.util.AppLanguage
import com.example.util.AppStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class RespiteWidgetSnapshot(
    val isRtl: Boolean,
    val title: String,
    val dateLabel: String,
    val todayLabel: String,
    val todayName: String,
    val todayRank: String,
    val tomorrowLabel: String,
    val tomorrowName: String,
    val tomorrowRank: String,
    val nextDutyLine: String,
    val onLeaveBadge: String,
    val hasOverdue: Boolean
)

object RespiteWidgetDataLoader {

    suspend fun load(context: Context, nowMillis: Long = System.currentTimeMillis()): RespiteWidgetSnapshot {
        val appContext = context.applicationContext
        val settingsManager = SettingsManager(appContext)
        val isUserSaved = settingsManager.isUserLoginSaved &&
            settingsManager.savedAccessRole == "USER"
        val isAdminSaved = settingsManager.isAdminLoginSaved &&
            settingsManager.savedAccessRole == "ADMINISTRATOR" &&
            settingsManager.isAdminPasswordVerified

        val profile = if (isUserSaved && !isAdminSaved) SettingsProfile.USER else SettingsProfile.ADMIN
        val store = settingsManager.storeFor(profile)
        val appLang = AppLanguage.fromCode(store.language)
        val locale = when (appLang) {
            AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
            AppLanguage.FRENCH -> Locale.FRENCH
            AppLanguage.ENGLISH -> Locale.ENGLISH
            AppLanguage.TAMAZIGHT -> Locale.forLanguageTag("fr")
        }

        val todayStart = Personnel.toStartOfDay(nowMillis)
        val tomorrowStart = todayStart + TimeUnit.DAYS.toMillis(1)
        val tomorrowEnd = todayStart + TimeUnit.DAYS.toMillis(2) - 1L
        val headerDate = SimpleDateFormat("EEE d MMM", locale).format(Date(nowMillis))

        val unassignedText = AppStrings.get("widget_unassigned", appLang)
        val todayLabel = AppStrings.get("home_today_duty_label", appLang)
        val tomorrowLabel = AppStrings.get("widget_tomorrow_duty_label", appLang)

        val db = AppDatabase.getDatabase(appContext)
        val rawPersonnel = db.personnelDao().getAllPersonnelIncludingDeletedOnce()
            .filter { !it.isDeleted }
        val allLeaves = db.leaveRecordDao().getAllLeavesOnce()
        val effectivePersonnel = ScheduledLeaveActivator.projectEffectivePersonnelForAlerts(
            personnelList = rawPersonnel,
            allLeaves = allLeaves,
            lang = appLang,
            todayMillisSnapshot = nowMillis
        )
        val personnelById = effectivePersonnel.associateBy { it.id }

        val allAssignments = db.permanenceDao().getAllAssignmentsOnce()
        val todayShift = allAssignments.firstOrNull {
            Personnel.toStartOfDay(it.dateMillis) == todayStart
        }
        val tomorrowShift = allAssignments.firstOrNull {
            Personnel.toStartOfDay(it.dateMillis) in tomorrowStart..tomorrowEnd
        }

        val todayPerson = todayShift?.let { personnelById[it.personnelId] }
        val tomorrowPerson = tomorrowShift?.let { personnelById[it.personnelId] }

        val onLeaveCount = effectivePersonnel.count { p ->
            !p.isReturnedToDuty && (
                p.status == LeaveStatus.AT_HOME ||
                    p.status == LeaveStatus.RETURNING_TODAY ||
                    p.status == LeaveStatus.OVERDUE
                )
        }
        val overdueCount = effectivePersonnel.count { p ->
            !p.isReturnedToDuty && p.status == LeaveStatus.OVERDUE
        }

        val onLeaveBadge = if (overdueCount > 0) {
            String.format(
                Locale.US,
                AppStrings.get("widget_on_leave_overdue_fmt", appLang),
                onLeaveCount,
                overdueCount
            )
        } else {
            String.format(
                Locale.US,
                AppStrings.get("widget_on_leave_fmt", appLang),
                onLeaveCount
            )
        }

        val linkedPersonnelId = store.selectedUserPersonnelId
        val linkedPerson = if (linkedPersonnelId > 0L) personnelById[linkedPersonnelId] else null
        val nextDutyLine = buildNextDutyLine(
            status = resolveUserNextPermanence(
                targetPersonnel = linkedPerson,
                allPersonnel = effectivePersonnel,
                allLeaves = allLeaves,
                allPermanenceAssignments = allAssignments,
                customOrderIds = settingsManager.permanenceCustomOrderIds,
                todayMillis = nowMillis
            ),
            appLang = appLang,
            locale = locale
        )

        return RespiteWidgetSnapshot(
            isRtl = appLang.isRtl,
            title = AppStrings.get("app_title", appLang).ifBlank { "Respite" },
            dateLabel = headerDate,
            todayLabel = todayLabel,
            todayName = todayPerson?.getLocalizedName(appLang) ?: unassignedText,
            todayRank = todayPerson?.let { formatRank(it.rank, appLang) } ?: "",
            tomorrowLabel = tomorrowLabel,
            tomorrowName = tomorrowPerson?.getLocalizedName(appLang) ?: unassignedText,
            tomorrowRank = tomorrowPerson?.let { formatRank(it.rank, appLang) } ?: "",
            nextDutyLine = nextDutyLine,
            onLeaveBadge = onLeaveBadge,
            hasOverdue = overdueCount > 0
        )
    }

    private fun buildNextDutyLine(
        status: UserNextPermanenceStatus,
        appLang: AppLanguage,
        locale: Locale
    ): String {
        val prefix = AppStrings.get("home_next_permanence_title", appLang)
        return when (status) {
            UserNextPermanenceStatus.Unlinked -> {
                "$prefix: ${AppStrings.get("widget_link_profile_short", appLang)}"
            }
            is UserNextPermanenceStatus.NotEligible -> {
                "$prefix: ${AppStrings.get("home_next_permanence_not_eligible", appLang)}"
            }
            is UserNextPermanenceStatus.NoneScheduled -> {
                "$prefix: ${AppStrings.get("home_next_permanence_none", appLang)}"
            }
            is UserNextPermanenceStatus.Scheduled -> {
                val dayFmt = SimpleDateFormat("d MMM", locale)
                val datePart = dayFmt.format(Date(status.startDateMillis))
                val whenPart = when (status.daysUntilStart) {
                    0L -> AppStrings.get("home_next_permanence_today", appLang)
                    1L -> AppStrings.get("home_next_permanence_tomorrow", appLang)
                    else -> String.format(
                        Locale.US,
                        AppStrings.get("home_next_permanence_in_days_fmt", appLang),
                        status.daysUntilStart
                    )
                }
                "$prefix: $whenPart • $datePart"
            }
        }
    }
}
