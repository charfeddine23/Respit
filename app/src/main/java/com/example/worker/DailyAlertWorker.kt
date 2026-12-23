package com.example.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.cloud.BackgroundAlertSyncHelper
import com.example.data.AppDatabase
import com.example.data.Personnel
import com.example.data.ScheduledLeaveActivator
import com.example.data.SettingsManager
import com.example.data.SettingsProfile
import com.example.util.AppLanguage
import com.example.util.LeaveNotificationHelper
import com.example.util.NotificationReliabilityHelper
import com.example.widget.RespiteWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.concurrent.TimeUnit

class DailyAlertAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        val action = intent?.action ?: return
        val shouldReschedule = action == ACTION_DAILY_ALERT_ALARM ||
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == ACTION_EXACT_ALARM_PERMISSION_CHANGED
        if (shouldReschedule) {
            DailyAlertScheduler.scheduleDailyCheck(appContext)
            if (action == ACTION_DAILY_ALERT_ALARM) {
                DailyAlertScheduler.enqueueImmediateCheck(appContext)
            }
        }
    }

    companion object {
        const val ACTION_DAILY_ALERT_ALARM = "com.example.ACTION_DAILY_USER_ALERT_ALARM"
        private const val ACTION_EXACT_ALARM_PERMISSION_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
    }
}

class DailyAlertWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val settingsManager = SettingsManager(applicationContext)
        val isUserSaved = settingsManager.isUserLoginSaved &&
            settingsManager.savedAccessRole == "USER"
        val isAdminSaved = settingsManager.isAdminLoginSaved &&
            settingsManager.savedAccessRole == "ADMINISTRATOR" &&
            settingsManager.isAdminPasswordVerified

        if (!isUserSaved && !isAdminSaved) {
            return@withContext Result.success()
        }

        val profile = if (isUserSaved && !isAdminSaved) SettingsProfile.USER else SettingsProfile.ADMIN
        val nowMillis = System.currentTimeMillis()
        val store = settingsManager.storeFor(profile)

        val appLang = AppLanguage.fromCode(store.language)
        if (profile == SettingsProfile.USER) {
            val chosenId = settingsManager.userSettings.selectedUserPersonnelId
            if (chosenId <= 0L) {
                DailyAlertScheduler.scheduleDailyCheck(applicationContext)
                return@withContext Result.success()
            }

            val targetHour = settingsManager.userSettings.userNotificationHour
            val targetMinute = settingsManager.userSettings.userNotificationMinute
            if (!DailyAlertScheduler.isAtOrAfterTodayScheduledTime(nowMillis, targetHour, targetMinute)) {
                DailyAlertScheduler.scheduleDailyCheck(applicationContext, targetHour, targetMinute)
                return@withContext Result.success()
            }

            BackgroundAlertSyncHelper.pullLatestForAlertsIfPossible(
                context = applicationContext,
                profile = SettingsProfile.USER,
                settingsManager = settingsManager
            )

            val db = AppDatabase.getDatabase(applicationContext)
            val rawPersonnel = db.personnelDao().getAllPersonnelIncludingDeletedOnce()
                .filter { !it.isDeleted }
            val allLeaves = db.leaveRecordDao().getAllLeavesOnce()
            val allPersonnel = ScheduledLeaveActivator.projectEffectivePersonnelForAlerts(
                personnelList = rawPersonnel,
                allLeaves = allLeaves,
                lang = appLang,
                todayMillisSnapshot = nowMillis
            )
            val todayStart = Personnel.toStartOfDay(nowMillis)
            val tomorrowEnd = todayStart + TimeUnit.DAYS.toMillis(2)
            val upcomingPermanence = db.permanenceDao().getAssignmentsBetween(todayStart, tomorrowEnd)

            LeaveNotificationHelper.checkDailyAlerts(
                context = applicationContext,
                personnelList = allPersonnel,
                permanenceAssignments = upcomingPermanence,
                scopedPersonnelId = chosenId,
                allKnownIds = allPersonnel.map { it.id },
                lang = store.language,
                nowMillis = nowMillis,
                alreadyDispatchedKeys = store.dispatchedNotificationKeys,
                viewedKeys = store.viewedNotificationKeys,
                onDispatchedKeys = { keys -> store.markNotificationsDispatched(keys) },
                leaveRecords = allLeaves
            )
            RespiteWidgetProvider.requestRefresh(applicationContext)
            DailyAlertScheduler.scheduleDailyCheck(applicationContext, targetHour, targetMinute)
            return@withContext Result.success()
        }

        // Administrator periodic background check with persistent dispatch/viewed deduplication
        BackgroundAlertSyncHelper.pullLatestForAlertsIfPossible(
            context = applicationContext,
            profile = SettingsProfile.ADMIN,
            settingsManager = settingsManager
        )
        val db = AppDatabase.getDatabase(applicationContext)
        ScheduledLeaveActivator.activateDueScheduledLeavesInDb(
            personnelDao = db.personnelDao(),
            leaveRecordDao = db.leaveRecordDao(),
            lang = appLang,
            todayMillisSnapshot = nowMillis
        )
        val allPersonnel = db.personnelDao().getAllPersonnelIncludingDeletedOnce()
            .filter { !it.isDeleted }
        val allLeaves = db.leaveRecordDao().getAllLeavesOnce()
        val todayStart = Personnel.toStartOfDay(nowMillis)
        val tomorrowEnd = todayStart + TimeUnit.DAYS.toMillis(2)
        val upcomingPermanence = db.permanenceDao().getAssignmentsBetween(todayStart, tomorrowEnd)

        LeaveNotificationHelper.checkDailyAlerts(
            context = applicationContext,
            personnelList = allPersonnel,
            permanenceAssignments = upcomingPermanence,
            scopedPersonnelId = null,
            allKnownIds = allPersonnel.map { it.id },
            lang = store.language,
            nowMillis = nowMillis,
            alreadyDispatchedKeys = store.dispatchedNotificationKeys,
            viewedKeys = store.viewedNotificationKeys,
            onDispatchedKeys = { keys -> store.markNotificationsDispatched(keys) },
            leaveRecords = allLeaves
        )
        RespiteWidgetProvider.requestRefresh(applicationContext)
        DailyAlertScheduler.scheduleDailyCheck(applicationContext)
        Result.success()
    }
}

object DailyAlertScheduler {
    private const val TAG = "DailyAlertScheduler"
    private const val PERIODIC_WORK_NAME = "respite_daily_leave_permanence_alerts"
    private const val SCHEDULED_USER_WORK_NAME = "respite_user_scheduled_evening_alert"
    private const val IMMEDIATE_ALARM_WORK_NAME = "respite_user_alarm_immediate_alert"
    private const val ALARM_REQUEST_CODE = 82040

    fun computeNextTriggerMillis(
        nowMillis: Long,
        hour: Int,
        minute: Int
    ): Long {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMillis) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun isAtOrAfterTodayScheduledTime(
        nowMillis: Long,
        hour: Int,
        minute: Int
    ): Boolean {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val targetCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return nowMillis >= targetCal.timeInMillis
    }

    fun enqueueImmediateCheck(context: Context) {
        runCatching {
            val work = OneTimeWorkRequestBuilder<DailyAlertWorker>()
                .setConstraints(Constraints.NONE)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                IMMEDIATE_ALARM_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                work
            )
        }.onFailure { error ->
            Log.w(TAG, "Failed to enqueue immediate daily alert check", error)
        }
    }

    fun scheduleDailyCheck(
        context: Context,
        overrideHour: Int? = null,
        overrideMinute: Int? = null
    ) {
        val appContext = context.applicationContext
        val settingsManager = SettingsManager(appContext)
        val isAdminActive = settingsManager.isAdminLoginSaved &&
            settingsManager.savedAccessRole == "ADMINISTRATOR" &&
            settingsManager.isAdminPasswordVerified
        val isUserActive = settingsManager.isUserLoginSaved && !isAdminActive
        val activeProfileStore = if (isUserActive) settingsManager.userSettings else settingsManager.adminSettings

        val targetHour = (overrideHour ?: activeProfileStore.userNotificationHour).coerceIn(0, 23)
        val targetMinute = (overrideMinute ?: activeProfileStore.userNotificationMinute).coerceIn(0, 59)

        val now = System.currentTimeMillis()
        val nextTriggerMillis = computeNextTriggerMillis(now, targetHour, targetMinute)
        val delayMillis = (nextTriggerMillis - now).coerceAtLeast(1_000L)

        runCatching {
            val intent = Intent(appContext, DailyAlertAlarmReceiver::class.java).apply {
                action = DailyAlertAlarmReceiver.ACTION_DAILY_ALERT_ALARM
            }
            val pi = PendingIntent.getBroadcast(
                appContext,
                ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            if (alarmManager != null) {
                alarmManager.cancel(pi)
                if (NotificationReliabilityHelper.canScheduleExactAlarms(appContext)) {
                    try {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTriggerMillis, pi)
                    } catch (sec: SecurityException) {
                        Log.w(TAG, "Exact alarm denied at runtime; falling back to inexact while-idle alarm", sec)
                        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTriggerMillis, pi)
                    }
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTriggerMillis, pi)
                }
            }
        }.onFailure { error ->
            Log.w(TAG, "Failed to schedule AlarmManager daily alert trigger", error)
        }

        runCatching {
            val scheduledWork = OneTimeWorkRequestBuilder<DailyAlertWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setConstraints(Constraints.NONE)
                .build()
            val workManager = WorkManager.getInstance(appContext)
            workManager.enqueueUniqueWork(
                SCHEDULED_USER_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                scheduledWork
            )

            val periodicFallback = PeriodicWorkRequestBuilder<DailyAlertWorker>(12, TimeUnit.HOURS)
                .setConstraints(Constraints.NONE)
                .build()
            workManager.enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicFallback
            )
        }.onFailure { error ->
            Log.w(TAG, "Failed to schedule WorkManager daily alert check", error)
        }
    }
}
