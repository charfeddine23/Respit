package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.auth.SavedCredentialVault

enum class AppThemeMode(val code: String, val titleAr: String) {
    LIGHT("light", "الوضع النهاري (افتراضي)"),
    DARK("dark", "الوضع الليلي");

    companion object {
        fun fromCode(code: String): AppThemeMode {
            return entries.find { it.code == code } ?: LIGHT
        }
    }
}

enum class SettingsProfile {
    ADMIN,
    USER
}

class SettingsManager(context: Context) {
    private val adminPrefs: SharedPreferences =
        context.getSharedPreferences("app_settings_prefs", Context.MODE_PRIVATE)
    private val userPrefs: SharedPreferences =
        context.getSharedPreferences("user_app_settings_prefs", Context.MODE_PRIVATE)
    private val credentialVault = SavedCredentialVault(context.applicationContext)

    @Volatile
    var activeProfile: SettingsProfile = SettingsProfile.ADMIN

    inner class ProfileSettingsStore internal constructor(
        private val storePrefs: SharedPreferences
    ) {
        private fun getString(key: String, default: String?): String? =
            try { storePrefs.getString(key, default) } catch (_: ClassCastException) { default }

        private fun getBoolean(key: String, default: Boolean): Boolean =
            try { storePrefs.getBoolean(key, default) } catch (_: ClassCastException) { default }

        private fun getInt(key: String, default: Int): Int =
            try { storePrefs.getInt(key, default) } catch (_: ClassCastException) { default }

        private fun getLong(key: String, default: Long): Long =
            try { storePrefs.getLong(key, default) } catch (_: ClassCastException) { default }

        private fun getStringSet(key: String, default: Set<String>): Set<String> =
            try { storePrefs.getStringSet(key, default) ?: default } catch (_: ClassCastException) { default }

        var themeMode: AppThemeMode
            get() {
                val code = getString(KEY_THEME_MODE, null)
                return if (code != null) {
                    AppThemeMode.fromCode(code)
                } else {
                    if (storePrefs.contains(KEY_DARK_MODE)) {
                        if (getBoolean(KEY_DARK_MODE, false)) AppThemeMode.DARK else AppThemeMode.LIGHT
                    } else {
                        AppThemeMode.LIGHT
                    }
                }
            }
            set(value) {
                storePrefs.edit {
                    putString(KEY_THEME_MODE, value.code)
                        .putBoolean(KEY_DARK_MODE, value == AppThemeMode.DARK)
                }
            }

        var isDarkMode: Boolean
            get() = themeMode == AppThemeMode.DARK
            set(value) {
                themeMode = if (value) AppThemeMode.DARK else AppThemeMode.LIGHT
            }

        var dutyThresholdDays: Int
            get() = getInt(KEY_DUTY_THRESHOLD, DEFAULT_DUTY_THRESHOLD)
            set(value) = storePrefs.edit { putInt(KEY_DUTY_THRESHOLD, value) }

        var selectedThemeEngineId: String
            get() = getString(KEY_THEME_ENGINE_ID, "") ?: ""
            set(value) = storePrefs.edit { putString(KEY_THEME_ENGINE_ID, value) }

        var lastCustomThemeEngineId: String
            get() = getString(KEY_LAST_THEME_ENGINE_ID, "") ?: ""
            set(value) = storePrefs.edit { putString(KEY_LAST_THEME_ENGINE_ID, value) }

        var isBiometricEnabled: Boolean
            get() = getBoolean(KEY_BIOMETRIC_ENABLED, false)
            set(value) = storePrefs.edit { putBoolean(KEY_BIOMETRIC_ENABLED, value) }

        var language: String
            get() = getString(KEY_LANGUAGE, "ar") ?: "ar"
            set(value) = storePrefs.edit { putString(KEY_LANGUAGE, value) }

        var pinnedNotificationIds: Set<String>
            get() = getStringSet(KEY_PINNED_NOTIFICATIONS, emptySet()).toSet()
            set(value) = storePrefs.edit { putStringSet(KEY_PINNED_NOTIFICATIONS, value) }

        var dismissedNotificationIds: Set<String>
            get() = getStringSet(KEY_DISMISSED_NOTIFICATIONS, emptySet()).toSet()
            set(value) = storePrefs.edit { putStringSet(KEY_DISMISSED_NOTIFICATIONS, value) }

        var isDynamicAnimationsEnabled: Boolean
            get() = getBoolean(KEY_DYNAMIC_ANIMATIONS, true)
            set(value) = storePrefs.edit { putBoolean(KEY_DYNAMIC_ANIMATIONS, value) }

        var isLivingLuxuryMode: Boolean
            get() = getBoolean(KEY_LIVING_LUXURY_MODE, false)
            set(value) = storePrefs.edit { putBoolean(KEY_LIVING_LUXURY_MODE, value) }

        var isNoScreenshotEnabled: Boolean
            get() = getBoolean(KEY_NO_SCREENSHOT_ENABLED, false)
            set(value) = storePrefs.edit { putBoolean(KEY_NO_SCREENSHOT_ENABLED, value) }

        var isFitToScreenEnabled: Boolean
            get() = getBoolean(KEY_FIT_TO_SCREEN, false)
            set(value) = storePrefs.edit { putBoolean(KEY_FIT_TO_SCREEN, value) }

        var recentSearches: List<String>
            get() {
                val raw = getString(KEY_RECENT_SEARCHES, null) ?: return emptyList()
                return try {
                    val array = org.json.JSONArray(raw)
                    val list = mutableListOf<String>()
                    for (i in 0 until array.length()) {
                        val item = array.optString(i, "")
                        if (item.isNotBlank()) list.add(item)
                    }
                    list.take(5)
                } catch (_: Exception) {
                    emptyList()
                }
            }
            set(value) {
                val array = org.json.JSONArray()
                value.take(5).forEach { array.put(it) }
                storePrefs.edit { putString(KEY_RECENT_SEARCHES, array.toString()) }
            }

        var selectedAnalyticsYear: Int
            get() = getInt(
                KEY_SELECTED_ANALYTICS_YEAR,
                java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            )
            set(value) = storePrefs.edit { putInt(KEY_SELECTED_ANALYTICS_YEAR, value) }

        var settingsUpdatedAtMillis: Long
            get() = getLong(KEY_SETTINGS_UPDATED_AT_MILLIS, 0L)
            set(value) = storePrefs.edit { putLong(KEY_SETTINGS_UPDATED_AT_MILLIS, value) }

        var pinnedPersonnelMap: Map<Long, Long>
            get() {
                val raw = getString(KEY_PINNED_PERSONNEL_MAP, null) ?: return emptyMap()
                return try {
                    val obj = org.json.JSONObject(raw)
                    val map = LinkedHashMap<Long, Long>()
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val keyStr = keys.next()
                        val id = keyStr.toLongOrNull() ?: continue
                        map[id] = obj.optLong(keyStr, 0L)
                    }
                    map
                } catch (_: Exception) {
                    emptyMap()
                }
            }
            set(value) {
                val obj = org.json.JSONObject()
                value.forEach { (id, ts) ->
                    if (id > 0L) obj.put(id.toString(), ts)
                }
                storePrefs.edit { putString(KEY_PINNED_PERSONNEL_MAP, obj.toString()) }
            }

        fun setPersonnelPin(personnelId: Long, isPinned: Boolean, pinnedAtMillis: Long) {
            if (personnelId <= 0L) return
            val updated = pinnedPersonnelMap.toMutableMap()
            updated[personnelId] = if (isPinned) pinnedAtMillis.coerceAtLeast(1L) else 0L
            pinnedPersonnelMap = updated
        }

        var selectedUserPersonnelId: Long
            get() = getLong(KEY_SELECTED_USER_PERSONNEL_ID, 0L)
            set(value) = storePrefs.edit { putLong(KEY_SELECTED_USER_PERSONNEL_ID, value.coerceAtLeast(0L)) }

        fun clearAll() {
            storePrefs.edit { clear() }
        }
    }

    val adminSettings: ProfileSettingsStore = ProfileSettingsStore(adminPrefs)
    val userSettings: ProfileSettingsStore = ProfileSettingsStore(userPrefs)

    fun storeFor(profile: SettingsProfile): ProfileSettingsStore =
        if (profile == SettingsProfile.USER) userSettings else adminSettings

    private val activeStore: ProfileSettingsStore
        get() = storeFor(activeProfile)

    companion object {
        private const val KEY_THEME_MODE = "pref_theme_mode"
        private const val KEY_DARK_MODE = "pref_dark_mode"
        private const val KEY_DUTY_THRESHOLD = "pref_duty_threshold_days"
        private const val KEY_BIOMETRIC_ENABLED = "pref_biometric_enabled"
        private const val KEY_LANGUAGE = "pref_language"
        private const val KEY_PINNED_NOTIFICATIONS = "pref_pinned_notifications"
        private const val KEY_DISMISSED_NOTIFICATIONS = "pref_dismissed_notifications"
        private const val KEY_DRIVE_SYNC_ENABLED = "pref_drive_sync_enabled"
        private const val KEY_LAST_DRIVE_BACKUP = "pref_last_drive_backup_time"
        private const val KEY_DYNAMIC_ANIMATIONS = "pref_dynamic_animations_enabled"
        private const val KEY_LIVING_LUXURY_MODE = "pref_living_luxury_mode"
        private const val KEY_NO_SCREENSHOT_ENABLED = "pref_no_screenshot_enabled"
        private const val KEY_THEME_ENGINE_ID = "pref_theme_engine_id"
        private const val KEY_LAST_THEME_ENGINE_ID = "pref_last_theme_engine_id"
        private const val KEY_FIT_TO_SCREEN = "pref_fit_to_screen_enabled"
        private const val KEY_RECENT_SEARCHES = "pref_recent_searches"
        private const val KEY_SELECTED_ANALYTICS_YEAR = "pref_selected_analytics_year"
        private const val KEY_SETTINGS_UPDATED_AT_MILLIS = "pref_settings_updated_at_millis"
        private const val KEY_PERMANENCE_ORDER_IDS = "pref_permanence_custom_order_ids"
        private const val KEY_ADMIN_PASSWORD_VERIFIED = "pref_admin_password_verified"
        private const val KEY_SAVED_ACCESS_ROLE = "pref_saved_access_role"
        private const val KEY_USER_LOGIN_SAVED = "pref_user_login_saved"
        private const val KEY_ADMIN_LOGIN_SAVED = "pref_admin_login_saved"
        private const val KEY_USER_CREDENTIALS_SAVED = "pref_user_credentials_saved"
        private const val KEY_ADMIN_CREDENTIALS_SAVED = "pref_admin_credentials_saved"
        private const val KEY_PINNED_PERSONNEL_MAP = "pref_pinned_personnel_map"
        private const val KEY_SELECTED_USER_PERSONNEL_ID = "pref_selected_user_personnel_id"
        const val DEFAULT_DUTY_THRESHOLD = 45
    }

    private fun safeGetAdminString(key: String, default: String?): String? =
        try { adminPrefs.getString(key, default) } catch (_: ClassCastException) { default }

    private fun safeGetAdminBoolean(key: String, default: Boolean): Boolean =
        try { adminPrefs.getBoolean(key, default) } catch (_: ClassCastException) { default }

    private fun safeGetAdminLong(key: String, default: Long): Long =
        try { adminPrefs.getLong(key, default) } catch (_: ClassCastException) { default }

    var themeMode: AppThemeMode
        get() = activeStore.themeMode
        set(value) { activeStore.themeMode = value }

    var isDarkMode: Boolean
        get() = activeStore.isDarkMode
        set(value) { activeStore.isDarkMode = value }

    var dutyThresholdDays: Int
        get() = activeStore.dutyThresholdDays
        set(value) { activeStore.dutyThresholdDays = value }

    var selectedThemeEngineId: String
        get() = activeStore.selectedThemeEngineId
        set(value) { activeStore.selectedThemeEngineId = value }

    var lastCustomThemeEngineId: String
        get() = activeStore.lastCustomThemeEngineId
        set(value) { activeStore.lastCustomThemeEngineId = value }

    var isBiometricEnabled: Boolean
        get() = activeStore.isBiometricEnabled
        set(value) { activeStore.isBiometricEnabled = value }

    var language: String
        get() = activeStore.language
        set(value) { activeStore.language = value }

    var pinnedNotificationIds: Set<String>
        get() = activeStore.pinnedNotificationIds
        set(value) { activeStore.pinnedNotificationIds = value }

    var dismissedNotificationIds: Set<String>
        get() = activeStore.dismissedNotificationIds
        set(value) { activeStore.dismissedNotificationIds = value }

    var isGoogleDriveSyncEnabled: Boolean
        get() = safeGetAdminBoolean(KEY_DRIVE_SYNC_ENABLED, false)
        set(value) = adminPrefs.edit { putBoolean(KEY_DRIVE_SYNC_ENABLED, value) }

    var lastGoogleDriveBackupTime: Long
        get() = safeGetAdminLong(KEY_LAST_DRIVE_BACKUP, 0L)
        set(value) = adminPrefs.edit { putLong(KEY_LAST_DRIVE_BACKUP, value) }

    var isDynamicAnimationsEnabled: Boolean
        get() = activeStore.isDynamicAnimationsEnabled
        set(value) { activeStore.isDynamicAnimationsEnabled = value }

    var isLivingLuxuryMode: Boolean
        get() = activeStore.isLivingLuxuryMode
        set(value) { activeStore.isLivingLuxuryMode = value }

    var isNoScreenshotEnabled: Boolean
        get() = activeStore.isNoScreenshotEnabled
        set(value) { activeStore.isNoScreenshotEnabled = value }

    var isFitToScreenEnabled: Boolean
        get() = activeStore.isFitToScreenEnabled
        set(value) { activeStore.isFitToScreenEnabled = value }

    var recentSearches: List<String>
        get() = activeStore.recentSearches
        set(value) { activeStore.recentSearches = value }

    var selectedAnalyticsYear: Int
        get() = activeStore.selectedAnalyticsYear
        set(value) { activeStore.selectedAnalyticsYear = value }

    fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        val current = recentSearches.toMutableList()
        current.remove(trimmed)
        current.add(0, trimmed)
        recentSearches = current.take(5)
    }

    fun removeRecentSearch(query: String) {
        val current = recentSearches.toMutableList()
        current.remove(query)
        recentSearches = current
    }

    fun clearRecentSearches() {
        recentSearches = emptyList()
    }

    var permanenceCustomOrderIds: List<Long>
        get() {
            val raw = safeGetAdminString(KEY_PERMANENCE_ORDER_IDS, null) ?: return emptyList()
            return try {
                val array = org.json.JSONArray(raw)
                val list = mutableListOf<Long>()
                for (i in 0 until array.length()) {
                    val id = array.optLong(i, 0L)
                    if (id > 0L && id !in list) list.add(id)
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
        }
        set(value) {
            val array = org.json.JSONArray()
            value.distinct().filter { it > 0L }.forEach { array.put(it) }
            adminPrefs.edit { putString(KEY_PERMANENCE_ORDER_IDS, array.toString()) }
        }

    var isAdminPasswordVerified: Boolean
        get() = safeGetAdminBoolean(KEY_ADMIN_PASSWORD_VERIFIED, false)
        set(value) = adminPrefs.edit { putBoolean(KEY_ADMIN_PASSWORD_VERIFIED, value) }

    var savedAccessRole: String
        get() = safeGetAdminString(KEY_SAVED_ACCESS_ROLE, "") ?: ""
        set(value) = adminPrefs.edit { putString(KEY_SAVED_ACCESS_ROLE, value) }

    var isUserLoginSaved: Boolean
        get() = safeGetAdminBoolean(KEY_USER_LOGIN_SAVED, false)
        set(value) = adminPrefs.edit { putBoolean(KEY_USER_LOGIN_SAVED, value) }

    var isAdminLoginSaved: Boolean
        get() = safeGetAdminBoolean(KEY_ADMIN_LOGIN_SAVED, false)
        set(value) = adminPrefs.edit { putBoolean(KEY_ADMIN_LOGIN_SAVED, value) }

    var isUserCredentialsSaved: Boolean
        get() = safeGetAdminBoolean(KEY_USER_CREDENTIALS_SAVED, false)
        set(value) = adminPrefs.edit { putBoolean(KEY_USER_CREDENTIALS_SAVED, value) }

    var isAdminCredentialsSaved: Boolean
        get() = safeGetAdminBoolean(KEY_ADMIN_CREDENTIALS_SAVED, false)
        set(value) = adminPrefs.edit { putBoolean(KEY_ADMIN_CREDENTIALS_SAVED, value) }

    fun saveUserLoginCredentials(email: String, password: String) {
        isUserCredentialsSaved = true
        credentialVault.saveCredentials(SavedCredentialVault.ROLE_USER, email, password)
    }

    fun loadUserLoginCredentials(): Pair<String, String>? {
        if (!isUserCredentialsSaved) return null
        return credentialVault.loadCredentials(SavedCredentialVault.ROLE_USER)
    }

    fun clearUserLoginCredentials() {
        isUserCredentialsSaved = false
        credentialVault.clearCredentials(SavedCredentialVault.ROLE_USER)
    }

    fun saveAdminLoginCredentials(email: String, password: String) {
        isAdminCredentialsSaved = true
        credentialVault.saveCredentials(SavedCredentialVault.ROLE_ADMIN, email, password)
    }

    fun loadAdminLoginCredentials(): Pair<String, String>? {
        if (!isAdminCredentialsSaved) return null
        return credentialVault.loadCredentials(SavedCredentialVault.ROLE_ADMIN)
    }

    fun clearAdminLoginCredentials() {
        isAdminCredentialsSaved = false
        credentialVault.clearCredentials(SavedCredentialVault.ROLE_ADMIN)
    }

    var settingsUpdatedAtMillis: Long
        get() = activeStore.settingsUpdatedAtMillis
        set(value) { activeStore.settingsUpdatedAtMillis = value }

    var pinnedPersonnelMap: Map<Long, Long>
        get() = activeStore.pinnedPersonnelMap
        set(value) { activeStore.pinnedPersonnelMap = value }

    fun setPersonnelPin(personnelId: Long, isPinned: Boolean, pinnedAtMillis: Long) {
        activeStore.setPersonnelPin(personnelId, isPinned, pinnedAtMillis)
    }

    var selectedUserPersonnelId: Long
        get() = userSettings.selectedUserPersonnelId
        set(value) { userSettings.selectedUserPersonnelId = value }
}

