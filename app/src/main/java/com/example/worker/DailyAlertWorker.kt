package com.example.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.AppDatabase
import com.example.data.Personnel
import com.example.data.SettingsManager
import com.example.data.SettingsProfile
import com.example.util.LeaveNotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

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
        val scopedPersonnelId = if (profile == SettingsProfile.USER) {
            val chosenId = settingsManager.userSettings.selectedUserPersonnelId
            if (chosenId <= 0L) return@withContext Result.success()
            chosenId
        } else {
            null
        }

        val db = AppDatabase.getDatabase(applicationContext)
        val allPersonnel = db.personnelDao().getAllPersonnelIncludingDeletedOnce()
            .filter { !it.isDeleted }
        val todayStart = Personnel.toStartOfDay(System.currentTimeMillis())
        val tomorrowEnd = todayStart + TimeUnit.DAYS.toMillis(2)
        val upcomingPermanence = db.permanenceDao().getAssignmentsBetween(todayStart, tomorrowEnd)
        val langCode = settingsManager.storeFor(profile).language

        LeaveNotificationHelper.checkDailyAlerts(
            context = applicationContext,
            personnelList = allPersonnel,
            permanenceAssignments = upcomingPermanence,
            scopedPersonnelId = scopedPersonnelId,
            allKnownIds = allPersonnel.map { it.id },
            lang = langCode
        )
        Result.success()
    }
}

object DailyAlertScheduler {
    private const val WORK_NAME = "respite_daily_leave_permanence_alerts"

    fun scheduleDailyCheck(context: Context) {
        runCatching {
            val request = PeriodicWorkRequestBuilder<DailyAlertWorker>(12, TimeUnit.HOURS)
                .setConstraints(Constraints.NONE)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
