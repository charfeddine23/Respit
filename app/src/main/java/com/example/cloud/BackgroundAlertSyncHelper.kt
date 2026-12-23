package com.example.cloud

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.data.AppDatabase
import com.example.data.SettingsManager
import com.example.data.SettingsProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

object BackgroundAlertSyncHelper {
    private const val TAG = "BackgroundAlertSync"
    private const val PULL_TIMEOUT_MS = 12_000L

    private fun isRobolectricRuntime(): Boolean =
        BuildConfig.DEBUG && Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    private fun hasValidatedNetwork(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        return runCatching {
            val active = cm.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(active) ?: return@runCatching false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }.getOrDefault(false)
    }

    /**
     * Best-effort short-timeout Firestore pull executed inside DailyAlertWorker so background
     * notifications reflect recent remote changes even when the user hasn't opened the app.
     */
    suspend fun pullLatestForAlertsIfPossible(
        context: Context,
        profile: SettingsProfile,
        settingsManager: SettingsManager
    ): Boolean {
        if (isRobolectricRuntime()) return false
        val appContext = context.applicationContext
        if (!hasValidatedNetwork(appContext)) return false

        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return false
        val workspaceAdminUid = if (profile == SettingsProfile.USER) {
            settingsManager.userWorkspaceAdminUid.trim()
        } else {
            currentUser.uid.trim()
        }
        if (workspaceAdminUid.isBlank()) return false

        return withTimeoutOrNull(PULL_TIMEOUT_MS) {
            runCatching {
                val dbId = appContext.getString(R.string.firestore_database_id)
                val root = FirebaseFirestore.getInstance(dbId)
                    .collection("users")
                    .document(workspaceAdminUid)
                val (personnelSnap, leavesSnap, permanenceSnap) = coroutineScope {
                    val personnelDeferred = async { root.collection("personnel").get(Source.SERVER).await() }
                    val leavesDeferred = async { root.collection("leaves").get(Source.SERVER).await() }
                    val permanenceDeferred = async { root.collection("permanence").get(Source.SERVER).await() }
                    Triple(
                        personnelDeferred.await(),
                        leavesDeferred.await(),
                        permanenceDeferred.await()
                    )
                }

                val remotePersonnel = personnelSnap.documents
                    .mapNotNull { FirestoreSyncMapper.personnelFromSnapshot(it)?.first }
                val remoteLeaves = leavesSnap.documents
                    .mapNotNull { FirestoreSyncMapper.leaveFromSnapshot(it)?.first }
                val remotePermanence = permanenceSnap.documents
                    .mapNotNull { FirestoreSyncMapper.permanenceFromSnapshot(it) }

                val db = AppDatabase.getDatabase(appContext)
                if (remotePersonnel.isNotEmpty()) {
                    val localById = db.personnelDao().getAllPersonnelIncludingDeletedOnce()
                        .associateBy { it.id }
                    val mergedPersonnel = remotePersonnel.map { remote ->
                        val local = localById[remote.id]
                        if (local != null) {
                            remote.copy(
                                isPinned = local.isPinned,
                                pinnedAtMillis = local.pinnedAtMillis
                            )
                        } else {
                            remote
                        }
                    }
                    db.personnelDao().insertAll(mergedPersonnel)
                }
                if (remoteLeaves.isNotEmpty()) {
                    db.leaveRecordDao().insertAll(remoteLeaves)
                }
                if (remotePermanence.isNotEmpty()) {
                    val existingBySlot = db.permanenceDao().getAllAssignmentsOnce()
                        .associateBy { FirestoreSyncMapper.permanenceDocId(it) }
                    val mergedPermanence = remotePermanence.map { remote ->
                        val existing = existingBySlot[FirestoreSyncMapper.permanenceDocId(remote)]
                        if (existing != null) remote.copy(id = existing.id) else remote
                    }
                    db.permanenceDao().upsertAll(mergedPermanence)
                }
                true
            }.getOrElse { error ->
                Log.w(TAG, "Background Firestore pull skipped after error", error)
                false
            }
        } ?: false
    }
}
