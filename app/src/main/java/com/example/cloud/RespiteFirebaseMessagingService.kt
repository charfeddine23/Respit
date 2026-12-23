package com.example.cloud

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.R
import com.example.data.SettingsManager
import com.example.data.SettingsProfile
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.LeaveNotificationHelper
import com.example.widget.RespiteWidgetProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

class RespiteFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val trimmed = token.trim()
        if (trimmed.length < 20) return
        val appContext = applicationContext
        val settingsManager = SettingsManager(appContext)
        settingsManager.fcmDeviceToken = trimmed
        settingsManager.fcmTokenSyncedAtMillis = 0L
        RespiteFcmTokenSync.syncTokenAsync(appContext, trimmed, force = true)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val appContext = applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                appContext,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val settingsManager = SettingsManager(appContext)
        val profile = if (settingsManager.savedAccessRole == "USER") {
            SettingsProfile.USER
        } else {
            SettingsProfile.ADMIN
        }
        val langCode = settingsManager.storeFor(profile).language
        val appLang = AppLanguage.fromCode(langCode)
        LeaveNotificationHelper.createNotificationChannel(appContext, langCode)

        val data = message.data
        val title = message.notification?.title?.takeIf { it.isNotBlank() }
            ?: data["title"]?.takeIf { it.isNotBlank() }
            ?: AppStrings.get("app_title", appLang)
        val body = message.notification?.body?.takeIf { it.isNotBlank() }
            ?: data["body"]?.takeIf { it.isNotBlank() }
            ?: return

        val priority = data["priority"]?.lowercase()
        val channelId = if (priority == "normal") {
            LeaveNotificationHelper.CHANNEL_ID
        } else {
            LeaveNotificationHelper.CHANNEL_URGENT_ID
        }

        val personnelId = data["personnelId"]?.toLongOrNull() ?: -1L
        val openPermanence = data["openPermanence"]?.equals("true", ignoreCase = true) == true
        val notifKey = data["notifKey"].orEmpty()
        val notificationId = if (notifKey.isNotBlank()) {
            200_000 + (abs(notifKey.hashCode()) % 700_000)
        } else {
            (System.currentTimeMillis() and 0x7FFFFFFFL).toInt().coerceAtLeast(200_000)
        }

        val contentIntent = LeaveNotificationHelper.buildContentPendingIntent(
            context = appContext,
            requestCode = notificationId,
            personnelId = personnelId,
            openPermanence = openPermanence,
            occurrenceKey = notifKey
        )

        val notification = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_notif_pulse)
            .setColor(LeaveNotificationHelper.COLOR_BLUE)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(body)
            )
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setGroup(LeaveNotificationHelper.GROUP_KEY_LEAVES)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(appContext).notify(notificationId, notification)
        }.onFailure { error ->
            Log.w(TAG, "Failed to post FCM push notification", error)
        }
        RespiteWidgetProvider.requestRefresh(appContext)
    }

    companion object {
        private const val TAG = "RespiteFCMService"
    }
}

object RespiteFcmTokenSync {
    private const val TAG = "RespiteFcmTokenSync"
    private const val TOKEN_MIN_LENGTH = 20
    private const val TOKEN_MAX_LENGTH = 4096
    private const val RESYNC_INTERVAL_MS = 6L * 60L * 60L * 1000L

    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun isRobolectricRuntime(): Boolean =
        BuildConfig.DEBUG && Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    fun syncCurrentTokenAsync(
        context: Context,
        force: Boolean = false,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        if (isRobolectricRuntime()) {
            onComplete?.invoke(false)
            return
        }
        val appContext = context.applicationContext
        syncScope.launch {
            val token = runCatching {
                FirebaseMessaging.getInstance().token.await()?.trim().orEmpty()
            }.getOrElse { error ->
                Log.w(TAG, "Unable to fetch FCM token", error)
                postResult(onComplete, false)
                return@launch
            }
            if (token.length !in TOKEN_MIN_LENGTH..TOKEN_MAX_LENGTH) {
                postResult(onComplete, false)
                return@launch
            }
            val settingsManager = SettingsManager(appContext)
            val changed = settingsManager.fcmDeviceToken != token
            if (changed) {
                settingsManager.fcmDeviceToken = token
                settingsManager.fcmTokenSyncedAtMillis = 0L
            }
            val synced = syncTokenToFirestoreIfPossible(appContext, token, force = force || changed)
            postResult(onComplete, synced)
        }
    }

    fun syncTokenAsync(
        context: Context,
        token: String,
        force: Boolean = false,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        if (isRobolectricRuntime()) {
            onComplete?.invoke(false)
            return
        }
        val appContext = context.applicationContext
        syncScope.launch {
            val synced = syncTokenToFirestoreIfPossible(appContext, token, force = force)
            postResult(onComplete, synced)
        }
    }

    private fun postResult(onComplete: ((Boolean) -> Unit)?, success: Boolean) {
        if (onComplete == null) return
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            onComplete(success)
        }
    }

    suspend fun syncTokenToFirestoreIfPossible(
        context: Context,
        rawToken: String,
        force: Boolean = false
    ): Boolean {
        if (isRobolectricRuntime()) return false
        val token = rawToken.trim()
        if (token.length !in TOKEN_MIN_LENGTH..TOKEN_MAX_LENGTH) return false

        val appContext = context.applicationContext
        val settingsManager = SettingsManager(appContext)
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return false

        val savedRole = settingsManager.savedAccessRole
        val role = when {
            savedRole == "ADMINISTRATOR" && settingsManager.isAdminPasswordVerified -> "ADMINISTRATOR"
            savedRole == "USER" && settingsManager.userWorkspaceAdminUid.isNotBlank() -> "USER"
            else -> return false
        }

        val workspaceAdminUid = if (role == "ADMINISTRATOR") {
            currentUser.uid
        } else {
            settingsManager.userWorkspaceAdminUid.trim()
        }
        if (workspaceAdminUid.isBlank()) return false

        val now = System.currentTimeMillis()
        if (!force &&
            settingsManager.fcmDeviceToken == token &&
            settingsManager.fcmTokenSyncedAtMillis > 0L &&
            (now - settingsManager.fcmTokenSyncedAtMillis) < RESYNC_INTERVAL_MS
        ) {
            return true
        }

        val personnelId = if (role == "USER") {
            settingsManager.userSettings.selectedUserPersonnelId.coerceAtLeast(0L)
        } else {
            settingsManager.adminSettings.selectedUserPersonnelId.coerceAtLeast(0L)
        }

        return runCatching {
            val dbId = appContext.getString(R.string.firestore_database_id)
            val docRef = FirebaseFirestore.getInstance(dbId)
                .collection("users")
                .document(workspaceAdminUid)
                .collection("fcm_tokens")
                .document(currentUser.uid)

            // Do not silently swallow get() errors: overwriting createdAt on an existing doc violates firestore.rules.
            val existingSnap = docRef.get().await()

            val payload = linkedMapOf<String, Any>(
                "uid" to currentUser.uid,
                "token" to token,
                "role" to role,
                "personnelId" to personnelId,
                "platform" to "android",
                "updatedAtMillis" to now,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingSnap.exists()) {
                val existingCreatedAt = existingSnap.getTimestamp("createdAt")
                if (existingCreatedAt != null) {
                    payload["createdAt"] = existingCreatedAt
                    docRef.set(payload).await()
                } else {
                    docRef.update(payload).await()
                }
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            }
            settingsManager.fcmDeviceToken = token
            settingsManager.fcmTokenSyncedAtMillis = now
            true
        }.getOrElse { error ->
            Log.w(TAG, "Failed to sync FCM token to Firestore", error)
            false
        }
    }
}
