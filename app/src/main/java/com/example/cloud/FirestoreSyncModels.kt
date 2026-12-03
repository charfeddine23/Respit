package com.example.cloud

import androidx.annotation.Keep
import com.example.data.LeaveRecord
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class CloudSyncPhase {
    LOCAL_ONLY_GUEST,
    IDLE,
    SYNCING,
    SYNCED,
    OFFLINE_PENDING,
    ERROR
}

data class CloudSyncStatusSnapshot(
    val phase: CloudSyncPhase = CloudSyncPhase.LOCAL_ONLY_GUEST,
    val lastSyncTimeMillis: Long = 0L,
    val syncedPersonnelCount: Int = 0,
    val syncedLeavesCount: Int = 0,
    val syncedPermanenceCount: Int = 0,
    val signedInEmail: String? = null,
    val isReadOnly: Boolean = false,
    val errorMessage: String? = null
)

data class SyncedAppSettings(
    val dutyThresholdDays: Int,
    val themeMode: String,
    val selectedThemeEngineId: String,
    val lastCustomThemeEngineId: String,
    val language: String,
    val isDynamicAnimationsEnabled: Boolean,
    val isLivingLuxuryMode: Boolean,
    val isBiometricEnabled: Boolean,
    val isNoScreenshotEnabled: Boolean,
    val isFitToScreenEnabled: Boolean,
    val isDriveSyncEnabled: Boolean,
    val lastDriveBackupTime: Long,
    val selectedAnalyticsYear: Int,
    val pinnedNotificationIds: List<String>,
    val dismissedNotificationIds: List<String>,
    val recentSearches: List<String>,
    val permanenceCustomOrderIds: List<Long>,
    val userNotificationHour: Int = 20,
    val userNotificationMinute: Int = 0,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Keep
@IgnoreExtraProperties
data class UserAccessLogEntry(
    val docId: String = "",
    val personnelId: Long = 0L,
    val personnelName: String = "",
    val personnelNameLatin: String = "",
    val rank: String = "",
    val eventType: String = "APP_LOGIN",
    val email: String = "",
    val deviceInfo: String = "",
    val timestampMillis: Long = 0L
)

object FirestoreSyncMapper {

    fun personnelDocId(personnel: Personnel): String = personnel.id.toString()

    fun leaveDocId(leave: LeaveRecord): String = leave.id.toString()

    fun permanenceDocId(assignment: PermanenceAssignment): String =
        "${assignment.yearMonth}_${assignment.dayOfMonth}"

    fun personnelSignature(p: Personnel): String = buildString {
        append(p.id).append('|')
        append(p.fullName).append('|')
        append(p.fullNameLatin).append('|')
        append(p.rank).append('|')
        append(p.registrationNumber).append('|')
        append(p.startDateMillis).append('|')
        append(p.returnDateMillis).append('|')
        append(p.isReturnedToDuty).append('|')
        append(p.leaveType).append('|')
        append(p.wilaya).append('|')
        append(p.notes).append('|')
        append(p.addedAtMillis).append('|')
        append(p.isPinned).append('|')
        append(p.pinnedAtMillis).append('|')
        append(p.isDeleted).append('|')
        append(p.deletedAtMillis)
    }

    fun leaveSignature(l: LeaveRecord): String = buildString {
        append(l.id).append('|')
        append(l.personnelId).append('|')
        append(l.personnelName).append('|')
        append(l.personnelNameLatin).append('|')
        append(l.rank).append('|')
        append(l.registrationNumber).append('|')
        append(l.leaveType).append('|')
        append(l.startDateMillis).append('|')
        append(l.returnDateMillis).append('|')
        append(l.durationDays).append('|')
        append(l.statusText).append('|')
        append(l.destinationWilaya).append('|')
        append(l.notes).append('|')
        append(l.createdAtMillis)
    }

    fun permanenceSignature(pa: PermanenceAssignment): String = buildString {
        append(pa.yearMonth).append('_').append(pa.dayOfMonth).append('|')
        append(pa.dateMillis).append('|')
        append(pa.dayOfWeek).append('|')
        append(pa.isWeekendDay).append('|')
        append(pa.weekendGroupId).append('|')
        append(pa.personnelId).append('|')
        append(pa.isLocked)
    }

    fun settingsSignature(s: SyncedAppSettings): String = buildString {
        append(s.dutyThresholdDays).append('|')
        append(s.themeMode).append('|')
        append(s.selectedThemeEngineId).append('|')
        append(s.lastCustomThemeEngineId).append('|')
        append(s.language).append('|')
        append(s.isDynamicAnimationsEnabled).append('|')
        append(s.isLivingLuxuryMode).append('|')
        append(s.isBiometricEnabled).append('|')
        append(s.isNoScreenshotEnabled).append('|')
        append(s.isFitToScreenEnabled).append('|')
        append(s.isDriveSyncEnabled).append('|')
        append(s.selectedAnalyticsYear).append('|')
        append(s.pinnedNotificationIds.joinToString(",")).append('|')
        append(s.dismissedNotificationIds.joinToString(",")).append('|')
        append(s.recentSearches.joinToString(",")).append('|')
        append(s.permanenceCustomOrderIds.joinToString(",")).append('|')
        append(s.userNotificationHour).append(':').append(s.userNotificationMinute)
    }

    fun personnelToMap(
        p: Personnel,
        updatedAtMillis: Long,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val safeLatin = p.fullNameLatin.take(200)
        val safeArabic = p.fullName.take(200).ifBlank { if (safeLatin.isBlank()) "غير محدد" else "" }
        val safeRank = p.rank.ifBlank { "جندي - Djoundi / Soldat" }.take(120)
        val safeReg = p.registrationNumber.ifBlank { "DZ-${p.id}" }.take(80)

        val map = linkedMapOf<String, Any>(
            "roomId" to p.id.coerceAtLeast(1L),
            "fullName" to safeArabic,
            "fullNameLatin" to safeLatin,
            "rank" to safeRank,
            "registrationNumber" to safeReg,
            "startDateMillis" to p.startDateMillis.coerceAtLeast(0L),
            "returnDateMillis" to p.returnDateMillis.coerceAtLeast(0L),
            "isReturnedToDuty" to p.isReturnedToDuty,
            "leaveType" to p.leaveType.take(100),
            "wilaya" to p.wilaya.take(120),
            "notes" to p.notes.take(2000),
            "addedAtMillis" to p.addedAtMillis.coerceAtLeast(0L),
            "isPinned" to p.isPinned,
            "pinnedAtMillis" to p.pinnedAtMillis.coerceAtLeast(0L),
            "isDeleted" to p.isDeleted,
            "deletedAtMillis" to p.deletedAtMillis.coerceAtLeast(0L),
            "updatedAtMillis" to updatedAtMillis.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    fun personnelFromSnapshot(doc: DocumentSnapshot): Pair<Personnel, Long>? {
        val roomId = doc.getLong("roomId") ?: doc.id.toLongOrNull() ?: return null
        if (roomId <= 0L) return null
        val fullName = doc.getString("fullName") ?: ""
        val fullNameLatin = doc.getString("fullNameLatin") ?: ""
        if (fullName.isBlank() && fullNameLatin.isBlank()) return null

        val personnel = Personnel(
            id = roomId,
            fullName = fullName,
            fullNameLatin = fullNameLatin,
            rank = doc.getString("rank")?.ifBlank { "جندي - Djoundi / Soldat" } ?: "جندي - Djoundi / Soldat",
            registrationNumber = doc.getString("registrationNumber")?.ifBlank { "DZ-$roomId" } ?: "DZ-$roomId",
            startDateMillis = doc.getLong("startDateMillis") ?: 0L,
            returnDateMillis = doc.getLong("returnDateMillis") ?: 0L,
            isReturnedToDuty = doc.getBoolean("isReturnedToDuty") ?: false,
            leaveType = doc.getString("leaveType") ?: "عطلة سنوية",
            wilaya = doc.getString("wilaya") ?: "16 - الجزائر - Alger",
            notes = doc.getString("notes") ?: "",
            addedAtMillis = doc.getLong("addedAtMillis") ?: 0L,
            isPinned = doc.getBoolean("isPinned") ?: false,
            pinnedAtMillis = doc.getLong("pinnedAtMillis") ?: 0L,
            isDeleted = doc.getBoolean("isDeleted") ?: false,
            deletedAtMillis = doc.getLong("deletedAtMillis") ?: 0L
        )
        val updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L
        return personnel to updatedAtMillis
    }

    fun leaveToMap(
        leave: LeaveRecord,
        updatedAtMillis: Long,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val safeLatin = leave.personnelNameLatin.take(200)
        val safeName = leave.personnelName.ifBlank { safeLatin }.ifBlank { "غير محدد" }.take(200)
        val safeRank = leave.rank.ifBlank { "جندي - Djoundi / Soldat" }.take(120)
        val safeReg = leave.registrationNumber.ifBlank { "DZ-${leave.personnelId}" }.take(80)
        val safeType = leave.leaveType.ifBlank { "عطلة سنوية" }.take(100)

        val map = linkedMapOf<String, Any>(
            "roomId" to leave.id.coerceAtLeast(1L),
            "personnelId" to leave.personnelId.coerceAtLeast(0L),
            "personnelName" to safeName,
            "personnelNameLatin" to safeLatin,
            "rank" to safeRank,
            "registrationNumber" to safeReg,
            "leaveType" to safeType,
            "startDateMillis" to leave.startDateMillis.coerceAtLeast(0L),
            "returnDateMillis" to leave.returnDateMillis.coerceAtLeast(0L),
            "durationDays" to leave.durationDays.coerceAtLeast(0L),
            "statusText" to leave.statusText.take(120),
            "destinationWilaya" to leave.destinationWilaya.take(120),
            "notes" to leave.notes.take(2000),
            "createdAtMillis" to leave.createdAtMillis.coerceAtLeast(0L),
            "updatedAtMillis" to updatedAtMillis.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    fun leaveFromSnapshot(doc: DocumentSnapshot): Pair<LeaveRecord, Long>? {
        val roomId = doc.getLong("roomId") ?: doc.id.toLongOrNull() ?: return null
        if (roomId <= 0L) return null
        val leave = LeaveRecord(
            id = roomId,
            personnelId = doc.getLong("personnelId") ?: 0L,
            personnelName = doc.getString("personnelName") ?: "غير محدد",
            personnelNameLatin = doc.getString("personnelNameLatin") ?: "",
            rank = doc.getString("rank") ?: "جندي - Djoundi / Soldat",
            registrationNumber = doc.getString("registrationNumber") ?: "DZ-000000",
            leaveType = doc.getString("leaveType") ?: "عطلة سنوية",
            startDateMillis = doc.getLong("startDateMillis") ?: 0L,
            returnDateMillis = doc.getLong("returnDateMillis") ?: 0L,
            durationDays = doc.getLong("durationDays") ?: 1L,
            statusText = doc.getString("statusText") ?: "جارية",
            destinationWilaya = doc.getString("destinationWilaya") ?: "",
            notes = doc.getString("notes") ?: "",
            createdAtMillis = doc.getLong("createdAtMillis") ?: System.currentTimeMillis()
        )
        val updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L
        return leave to updatedAtMillis
    }

    fun permanenceToMap(
        pa: PermanenceAssignment,
        updatedAtMillis: Long,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val map = linkedMapOf<String, Any>(
            "roomId" to pa.id.coerceAtLeast(0L),
            "yearMonth" to pa.yearMonth,
            "dayOfMonth" to pa.dayOfMonth.coerceIn(1, 31),
            "dateMillis" to pa.dateMillis.coerceAtLeast(0L),
            "dayOfWeek" to pa.dayOfWeek.coerceIn(1, 7),
            "isWeekendDay" to pa.isWeekendDay,
            "weekendGroupId" to pa.weekendGroupId.take(80),
            "personnelId" to pa.personnelId.coerceAtLeast(0L),
            "isLocked" to pa.isLocked,
            "updatedAtMillis" to updatedAtMillis.coerceAtLeast(pa.updatedAtMillis).coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    fun permanenceFromSnapshot(doc: DocumentSnapshot): PermanenceAssignment? {
        val yearMonth = doc.getString("yearMonth") ?: return null
        val dayOfMonth = (doc.getLong("dayOfMonth") ?: return null).toInt()
        if (dayOfMonth !in 1..31) return null
        return PermanenceAssignment(
            id = doc.getLong("roomId") ?: 0L,
            yearMonth = yearMonth,
            dayOfMonth = dayOfMonth,
            dateMillis = doc.getLong("dateMillis") ?: 0L,
            dayOfWeek = (doc.getLong("dayOfWeek") ?: 1L).toInt().coerceIn(1, 7),
            isWeekendDay = doc.getBoolean("isWeekendDay") ?: false,
            weekendGroupId = doc.getString("weekendGroupId") ?: "",
            personnelId = doc.getLong("personnelId") ?: 0L,
            isLocked = doc.getBoolean("isLocked") ?: false,
            updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L
        )
    }

    fun settingsToMap(
        s: SyncedAppSettings,
        updatedAtMillis: Long,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val safeThemeMode = if (s.themeMode == "dark") "dark" else "light"
        val safeLang = if (s.language in setOf("ar", "fr", "en", "tzm")) s.language else "ar"
        val map = linkedMapOf<String, Any>(
            "dutyThresholdDays" to s.dutyThresholdDays.coerceIn(1, 365),
            "themeMode" to safeThemeMode,
            "selectedThemeEngineId" to s.selectedThemeEngineId.take(80),
            "lastCustomThemeEngineId" to s.lastCustomThemeEngineId.take(80),
            "language" to safeLang,
            "isDynamicAnimationsEnabled" to s.isDynamicAnimationsEnabled,
            "isLivingLuxuryMode" to s.isLivingLuxuryMode,
            "isBiometricEnabled" to s.isBiometricEnabled,
            "isNoScreenshotEnabled" to s.isNoScreenshotEnabled,
            "isFitToScreenEnabled" to s.isFitToScreenEnabled,
            "isDriveSyncEnabled" to s.isDriveSyncEnabled,
            "lastDriveBackupTime" to s.lastDriveBackupTime.coerceAtLeast(0L),
            "selectedAnalyticsYear" to s.selectedAnalyticsYear.coerceIn(2000, 2100),
            "pinnedNotificationIds" to s.pinnedNotificationIds.distinct().take(200),
            "dismissedNotificationIds" to s.dismissedNotificationIds.distinct().take(500),
            "recentSearches" to s.recentSearches.distinct().take(10),
            "permanenceCustomOrderIds" to s.permanenceCustomOrderIds.distinct().filter { it > 0L }.take(500),
            "userNotificationHour" to s.userNotificationHour.coerceIn(0, 23),
            "userNotificationMinute" to s.userNotificationMinute.coerceIn(0, 59),
            "updatedAtMillis" to updatedAtMillis.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    fun settingsFromSnapshot(doc: DocumentSnapshot): SyncedAppSettings? {
        if (!doc.exists()) return null
        val pinned = (doc.get("pinnedNotificationIds") as? List<*>)
            ?.mapNotNull { it as? String }
            ?.filter { it.isNotBlank() }
            ?: emptyList()
        val dismissed = (doc.get("dismissedNotificationIds") as? List<*>)
            ?.mapNotNull { it as? String }
            ?.filter { it.isNotBlank() }
            ?: emptyList()
        val recent = (doc.get("recentSearches") as? List<*>)
            ?.mapNotNull { it as? String }
            ?.filter { it.isNotBlank() }
            ?.take(5)
            ?: emptyList()
        val permOrder = (doc.get("permanenceCustomOrderIds") as? List<*>)
            ?.mapNotNull { (it as? Number)?.toLong() }
            ?.filter { it > 0L }
            ?.distinct()
            ?: emptyList()

        return SyncedAppSettings(
            dutyThresholdDays = (doc.getLong("dutyThresholdDays") ?: 45L).toInt().coerceIn(1, 365),
            themeMode = doc.getString("themeMode") ?: "light",
            selectedThemeEngineId = doc.getString("selectedThemeEngineId") ?: "",
            lastCustomThemeEngineId = doc.getString("lastCustomThemeEngineId") ?: "",
            language = doc.getString("language") ?: "ar",
            isDynamicAnimationsEnabled = doc.getBoolean("isDynamicAnimationsEnabled") ?: true,
            isLivingLuxuryMode = doc.getBoolean("isLivingLuxuryMode") ?: false,
            isBiometricEnabled = doc.getBoolean("isBiometricEnabled") ?: false,
            isNoScreenshotEnabled = doc.getBoolean("isNoScreenshotEnabled") ?: false,
            isFitToScreenEnabled = doc.getBoolean("isFitToScreenEnabled") ?: false,
            isDriveSyncEnabled = doc.getBoolean("isDriveSyncEnabled") ?: false,
            lastDriveBackupTime = doc.getLong("lastDriveBackupTime") ?: 0L,
            selectedAnalyticsYear = (doc.getLong("selectedAnalyticsYear") ?: 2026L).toInt().coerceIn(2000, 2100),
            pinnedNotificationIds = pinned,
            dismissedNotificationIds = dismissed,
            recentSearches = recent,
            permanenceCustomOrderIds = permOrder,
            userNotificationHour = (doc.getLong("userNotificationHour") ?: 20L).toInt().coerceIn(0, 23),
            userNotificationMinute = (doc.getLong("userNotificationMinute") ?: 0L).toInt().coerceIn(0, 59),
            updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L
        )
    }

    fun userAccessLogToMap(entry: UserAccessLogEntry): Map<String, Any> {
        val allowedEvent = if (entry.eventType in setOf("APP_LOGIN", "PERSONA_SELECTED", "PERSONA_SWITCHED")) {
            entry.eventType
        } else {
            "APP_LOGIN"
        }
        return linkedMapOf(
            "personnelId" to entry.personnelId.coerceAtLeast(0L),
            "personnelName" to entry.personnelName.take(200),
            "personnelNameLatin" to entry.personnelNameLatin.take(200),
            "rank" to entry.rank.take(120),
            "eventType" to allowedEvent,
            "email" to entry.email.take(200),
            "deviceInfo" to entry.deviceInfo.take(160),
            "timestampMillis" to entry.timestampMillis.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun userAccessLogFromSnapshot(doc: DocumentSnapshot): UserAccessLogEntry? {
        if (!doc.exists()) return null
        return UserAccessLogEntry(
            docId = doc.id,
            personnelId = (doc.getLong("personnelId") ?: 0L).coerceAtLeast(0L),
            personnelName = doc.getString("personnelName") ?: "",
            personnelNameLatin = doc.getString("personnelNameLatin") ?: "",
            rank = doc.getString("rank") ?: "",
            eventType = doc.getString("eventType") ?: "APP_LOGIN",
            email = doc.getString("email") ?: "",
            deviceInfo = doc.getString("deviceInfo") ?: "",
            timestampMillis = (doc.getLong("timestampMillis") ?: 0L).coerceAtLeast(0L)
        )
    }
}
