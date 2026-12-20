package com.example.util

enum class AppLanguage(val code: String, val displayName: String, val isRtl: Boolean) {
    ARABIC("ar", "العربية", true),
    TAMAZIGHT("tzm", "Tamazight", false),
    FRENCH("fr", "Français", false),
    ENGLISH("en", "English", false);

    companion object {
        fun fromCode(code: String): AppLanguage {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ARABIC
        }
    }
}

object AppStrings {
    fun get(key: String, lang: AppLanguage): String {
        return when (lang) {
            AppLanguage.ARABIC -> stringsAr[key] ?: stringsEn[key] ?: key
            AppLanguage.TAMAZIGHT -> stringsTzm[key] ?: stringsFr[key] ?: stringsEn[key] ?: key
            AppLanguage.FRENCH -> stringsFr[key] ?: stringsEn[key] ?: key
            AppLanguage.ENGLISH -> stringsEn[key] ?: stringsAr[key] ?: key
        }
    }
}
