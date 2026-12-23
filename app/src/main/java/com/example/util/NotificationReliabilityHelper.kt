package com.example.util

import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.data.SettingsManager

data class NotificationReliabilitySnapshot(
    val notificationsEnabled: Boolean,
    val urgentChannelHighImportance: Boolean,
    val canScheduleExactAlarms: Boolean,
    val ignoringBatteryOptimizations: Boolean,
    val fcmTokenReady: Boolean,
    val fcmTokenSynced: Boolean
) {
    val allLocalChecksPassing: Boolean
        get() = notificationsEnabled &&
            urgentChannelHighImportance &&
            canScheduleExactAlarms &&
            ignoringBatteryOptimizations
}

object NotificationReliabilityHelper {

    fun snapshot(
        context: Context,
        settingsManager: SettingsManager = SettingsManager(context.applicationContext)
    ): NotificationReliabilitySnapshot {
        val appContext = context.applicationContext
        val notificationsEnabled = isNotificationsEnabled(appContext)
        val urgentHigh = if (notificationsEnabled) {
            isUrgentChannelHighImportance(appContext)
        } else {
            false
        }
        val token = settingsManager.fcmDeviceToken
        val tokenReady = token.length >= 20
        val tokenSynced = tokenReady && settingsManager.fcmTokenSyncedAtMillis > 0L

        return NotificationReliabilitySnapshot(
            notificationsEnabled = notificationsEnabled,
            urgentChannelHighImportance = urgentHigh,
            canScheduleExactAlarms = canScheduleExactAlarms(appContext),
            ignoringBatteryOptimizations = isIgnoringBatteryOptimizations(appContext),
            fcmTokenReady = tokenReady,
            fcmTokenSynced = tokenSynced
        )
    }

    fun isNotificationsEnabled(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (!runtimeGranted) return false
        return runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(true)
    }

    fun isUrgentChannelHighImportance(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return isNotificationsEnabled(context)
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        val channel = nm.getNotificationChannel(LeaveNotificationHelper.CHANNEL_URGENT_ID)
            ?: return isNotificationsEnabled(context)
        return channel.importance >= NotificationManager.IMPORTANCE_HIGH
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return false
        return runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return true
        return runCatching {
            powerManager.isIgnoringBatteryOptimizations(context.packageName)
        }.getOrDefault(false)
    }

    fun openNotificationChannelSettings(context: Context) {
        val intent = if (!isNotificationsEnabled(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            LeaveNotificationHelper.createNotificationChannel(context)
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, LeaveNotificationHelper.CHANNEL_URGENT_ID)
            }
        } else {
            buildAppDetailsIntent(context)
        }
        launchWithFallback(context, intent)
    }

    fun openExactAlarmSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        } else {
            buildAppDetailsIntent(context)
        }
        launchWithFallback(context, intent)
    }

    /**
     * Opens the zero-permission system list of apps exempt from battery optimizations.
     * Avoids REQUEST_IGNORE_BATTERY_OPTIMIZATIONS restricted permission per Google Play policy.
     */
    fun openBatteryOptimizationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        } else {
            buildAppDetailsIntent(context)
        }
        launchWithFallback(context, intent)
    }

    private fun buildAppDetailsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }

    private fun launchWithFallback(context: Context, primaryIntent: Intent) {
        val launched = runCatching {
            if (context !is Activity) {
                primaryIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(primaryIntent)
            true
        }.getOrDefault(false)

        if (!launched) {
            runCatching {
                val fallback = buildAppDetailsIntent(context)
                if (context !is Activity) {
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            }
        }
    }
}
