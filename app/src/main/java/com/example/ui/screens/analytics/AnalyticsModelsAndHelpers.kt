package com.example.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.example.util.AppLanguage


internal enum class MonthlyChartMetric { COUNT, DAYS }
internal enum class PersonnelStatsSort { LEAVES_DESC, DAYS_DESC, DUTY_DESC }
internal enum class AnalyticsSectionTab { OVERVIEW, CHARTS, PERSONNEL }

internal val analyticsPalette = listOf(
    Color(0xFF0F766E), // Deep Teal
    Color(0xFF0284C7), // Steel Sky
    Color(0xFF059669), // Emerald
    Color(0xFFD97706), // Warm Amber
    Color(0xFF4F46E5), // Muted Indigo
    Color(0xFF64748B), // Cool Slate
    Color(0xFF0891B2), // Ocean Cyan
    Color(0xFFDC2626)  // Crimson Alert
)


internal fun getLocalizedMonthShortNames(lang: AppLanguage): List<String> = when (lang) {
    AppLanguage.ARABIC -> listOf("جان", "فيف", "مار", "أفر", "ماي", "جوا", "جوي", "أوت", "سبت", "أكت", "نوف", "ديس")
    AppLanguage.TAMAZIGHT -> listOf("Yen", "Fur", "Meɣ", "Yeb", "Mag", "Yun", "Yul", "Ɣuc", "Cte", "Tub", "Wam", "Duj")
    AppLanguage.FRENCH -> listOf("Jan", "Fév", "Mar", "Avr", "Mai", "Juin", "Juil", "Aoû", "Sep", "Oct", "Nov", "Déc")
    AppLanguage.ENGLISH -> listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
}

internal fun getLocalizedMonthFullNames(lang: AppLanguage): List<String> = when (lang) {
    AppLanguage.ARABIC -> listOf(
        "جانفي", "فيفري", "مارس", "أفريل", "ماي", "جوان",
        "جويلية", "أوت", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )
    AppLanguage.TAMAZIGHT -> listOf(
        "Yennayer", "Fuṛaṛ", "Meɣres", "Yebrir", "Maggu", "Yunyu",
        "Yulyu", "Ɣuct", "Ctember", "Tuber", "Wamber", "Dujembeṛ"
    )
    AppLanguage.FRENCH -> listOf(
        "Janvier", "Février", "Mars", "Avril", "Mai", "Juin",
        "Juillet", "Août", "Septembre", "Octobre", "Novembre", "Décembre"
    )
    AppLanguage.ENGLISH -> listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
}
