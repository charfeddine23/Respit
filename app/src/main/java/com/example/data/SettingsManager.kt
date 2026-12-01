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

class SettingsManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("app_settings_prefs", Context.MODE_PRIVATE)
    private val credentialVault = SavedCredentialVault(context.applicationContext)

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
        private const val KEY_PERMANENCE_ORDER_IDS = "pref_permanence_custom_order_ids"
        private const val KEY_ADMIN_PASSWORD_VERIFIED = "pref_admin_password_verified"
        private const val KEY_SAVED_ACCESS_ROLE = "pref_saved_access_role"
        private const val KEY_USER_LOGIN_SAVED = "pref_user_login_saved"
        private const val KEY_ADMIN_LOGIN_SAVED = "pref_admin_login_saved"
        private const val KEY_USER_CREDENTIALS_SAVED = "pref_user_credentials_saved"
        private const val KEY_ADMIN_CREDENTIALS_SAVED = "pref_admin_credentials_saved"
        const val DEFAULT_DUTY_THRESHOLD = 45
    }

    private fun safeGetString(key: String, default: String?): String? =
        try { prefs.getString(key, default) } catch (_: ClassCastException) { default }

    private fun safeGetBoolean(key: String, default: Boolean): Boolean =
        try { prefs.getBoolean(key, default) } catch (_: ClassCastException) { default }

    private fun safeGetInt(key: String, default: Int): Int =
        try { prefs.getInt(key, default) } catch (_: ClassCastException) { default }

    private fun safeGetLong(key: String, default: Long): Long =
        try { prefs.getLong(key, default) } catch (_: ClassCastException) { default }

    private fun safeGetStringSet(key: String, default: Set<String>): Set<String> =
        try { prefs.getStringSet(key, default) ?: default } catch (_: ClassCastException) { default }

    var themeMode: AppThemeMode
        get() {
            val code = safeGetString(KEY_THEME_MODE, null)
            return if (code != null) {
                AppThemeMode.fromCode(code)
            } else {
                // Default to LIGHT mode unless explicitly saved as dark mode
                if (prefs.contains(KEY_DARK_MODE)) {
                    if (safeGetBoolean(KEY_DARK_MODE, false)) AppThemeMode.DARK else AppThemeMode.LIGHT
                } else {
                    AppThemeMode.LIGHT
                }
            }
        }
        set(value) {
            prefs.edit {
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
        get() = safeGetInt(KEY_DUTY_THRESHOLD, DEFAULT_DUTY_THRESHOLD)
        set(value) = prefs.edit { putInt(KEY_DUTY_THRESHOLD, value) }

    var selectedThemeEngineId: String
        get() = safeGetString(KEY_THEME_ENGINE_ID, "") ?: ""
        set(value) = prefs.edit { putString(KEY_THEME_ENGINE_ID, value) }

    var lastCustomThemeEngineId: String
        get() = safeGetString(KEY_LAST_THEME_ENGINE_ID, "") ?: ""
        set(value) = prefs.edit { putString(KEY_LAST_THEME_ENGINE_ID, value) }

    var isBiometricEnabled: Boolean
        get() = safeGetBoolean(KEY_BIOMETRIC_ENABLED, false)
        set(value) = prefs.edit { putBoolean(KEY_BIOMETRIC_ENABLED, value) }

    var language: String
        get() = safeGetString(KEY_LANGUAGE, "ar") ?: "ar"
        set(value) = prefs.edit { putString(KEY_LANGUAGE, value) }

    var pinnedNotificationIds: Set<String>
        get() = safeGetStringSet(KEY_PINNED_NOTIFICATIONS, emptySet()).toSet()
        set(value) = prefs.edit { putStringSet(KEY_PINNED_NOTIFICATIONS, value) }

    var dismissedNotificationIds: Set<String>
        get() = safeGetStringSet(KEY_DISMISSED_NOTIFICATIONS, emptySet()).toSet()
        set(value) = prefs.edit { putStringSet(KEY_DISMISSED_NOTIFICATIONS, value) }

    var isGoogleDriveSyncEnabled: Boolean
        get() = safeGetBoolean(KEY_DRIVE_SYNC_ENABLED, false)
        set(value) = prefs.edit { putBoolean(KEY_DRIVE_SYNC_ENABLED, value) }

    var lastGoogleDriveBackupTime: Long
        get() = safeGetLong(KEY_LAST_DRIVE_BACKUP, 0L)
        set(value) = prefs.edit { putLong(KEY_LAST_DRIVE_BACKUP, value) }

    var isDynamicAnimationsEnabled: Boolean
        get() = safeGetBoolean(KEY_DYNAMIC_ANIMATIONS, true) // default true for lively UI
        set(value) = prefs.edit { putBoolean(KEY_DYNAMIC_ANIMATIONS, value) }

    var isLivingLuxuryMode: Boolean
        get() = safeGetBoolean(KEY_LIVING_LUXURY_MODE, false)
        set(value) = prefs.edit { putBoolean(KEY_LIVING_LUXURY_MODE, value) }

    var isNoScreenshotEnabled: Boolean
        get() = safeGetBoolean(KEY_NO_SCREENSHOT_ENABLED, false) // Disabled by default; toggle in Security Settings
        set(value) = prefs.edit { putBoolean(KEY_NO_SCREENSHOT_ENABLED, value) }

    var isFitToScreenEnabled: Boolean
        get() = safeGetBoolean(KEY_FIT_TO_SCREEN, false)
        set(value) = prefs.edit { putBoolean(KEY_FIT_TO_SCREEN, value) }

    var recentSearches: List<String>
        get() {
            val raw = safeGetString("pref_recent_searches", null) ?: return emptyList()
            return try {
                val array = org.json.JSONArray(raw)
                val list = mutableListOf<String>()
                for (i in 0 until array.length()) {
                    val item = array.optString(i, "")
                    if (item.isNotBlank()) list.add(item)
                }
                list.take(5)
            } catch (e: Exception) {
                emptyList()
            }
        }
        set(value) {
            val array = org.json.JSONArray()
            value.take(5).forEach { array.put(it) }
            prefs.edit { putString("pref_recent_searches", array.toString()) }
        }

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
            val raw = safeGetString(KEY_PERMANENCE_ORDER_IDS, null) ?: return emptyList()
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
            prefs.edit { putString(KEY_PERMANENCE_ORDER_IDS, array.toString()) }
        }

    var isAdminPasswordVerified: Boolean
        get() = safeGetBoolean(KEY_ADMIN_PASSWORD_VERIFIED, false)
        set(value) = prefs.edit { putBoolean(KEY_ADMIN_PASSWORD_VERIFIED, value) }

    var savedAccessRole: String
        get() = safeGetString(KEY_SAVED_ACCESS_ROLE, "") ?: ""
        set(value) = prefs.edit { putString(KEY_SAVED_ACCESS_ROLE, value) }

    var isUserLoginSaved: Boolean
        get() = safeGetBoolean(KEY_USER_LOGIN_SAVED, false)
        set(value) = prefs.edit { putBoolean(KEY_USER_LOGIN_SAVED, value) }

    var isAdminLoginSaved: Boolean
        get() = safeGetBoolean(KEY_ADMIN_LOGIN_SAVED, false)
        set(value) = prefs.edit { putBoolean(KEY_ADMIN_LOGIN_SAVED, value) }

    var isUserCredentialsSaved: Boolean
        get() = safeGetBoolean(KEY_USER_CREDENTIALS_SAVED, false)
        set(value) = prefs.edit { putBoolean(KEY_USER_CREDENTIALS_SAVED, value) }

    var isAdminCredentialsSaved: Boolean
        get() = safeGetBoolean(KEY_ADMIN_CREDENTIALS_SAVED, false)
        set(value) = prefs.edit { putBoolean(KEY_ADMIN_CREDENTIALS_SAVED, value) }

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
        get() = safeGetLong("pref_settings_updated_at_millis", 0L)
        set(value) = prefs.edit { putLong("pref_settings_updated_at_millis", value) }
}

