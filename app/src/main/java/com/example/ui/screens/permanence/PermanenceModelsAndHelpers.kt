package com.example.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.example.data.PermanenceDayEvaluation
import com.example.data.PermanenceRankCategory
import com.example.data.PermanenceScheduler
import com.example.util.AppLanguage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal enum class PermanenceSubTab {
    CALENDAR,
    LIST,
    ROSTER
}

internal data class PermanenceWeekRow(
    val weekIndex: Int,
    val weekdaysByDow: Map<Int, PermanenceDayEvaluation>, // SUNDAY..WEDNESDAY
    val weekendDays: List<PermanenceDayEvaluation>       // THURSDAY..SATURDAY
)

internal data class PermanenceArchiveMonthEntry(
    val yearMonth: String,
    val monthTitle: String,
    val archivedDays: List<PermanenceDayEvaluation>,
    val weekRows: List<PermanenceWeekRow>,
    val completedWeekendsCount: Int
)

internal fun isPermanenceDayArchived(
    dayEval: PermanenceDayEvaluation,
    todayStart: Long
): Boolean = PermanenceScheduler.isArchivedDay(
    dateMillis = dayEval.dateMillis,
    isWeekendDay = dayEval.isWeekendDay,
    todayMillis = todayStart
)

internal fun formatPermanenceMonthTitle(
    year: Int,
    monthZeroBased: Int,
    lang: AppLanguage
): String {
    val locale = when (lang) {
        AppLanguage.ARABIC -> Locale.forLanguageTag("ar")
        AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> Locale.FRENCH
        AppLanguage.ENGLISH -> Locale.ENGLISH
    }
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, monthZeroBased)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return SimpleDateFormat("MMMM yyyy", locale).format(cal.time)
        .replaceFirstChar { it.uppercase() }
}

internal fun calmSoftRedAccent(isDark: Boolean): Color =
    if (isDark) Color(0xFFD2707D) else Color(0xFFB94D5C)


internal fun buildWeekRows(days: List<PermanenceDayEvaluation>): List<PermanenceWeekRow> {
    if (days.isEmpty()) return emptyList()
    val rows = mutableListOf<PermanenceWeekRow>()
    var weekIdx = 1
    var curWeekdays = mutableMapOf<Int, PermanenceDayEvaluation>()
    var curWeekends = mutableListOf<PermanenceDayEvaluation>()

    days.forEach { d ->
        // Start a new week row when Sunday arrives and the current row already has entries
        if (d.dayOfWeek == Calendar.SUNDAY && (curWeekdays.isNotEmpty() || curWeekends.isNotEmpty())) {
            rows += PermanenceWeekRow(weekIdx++, curWeekdays.toMap(), curWeekends.toList())
            curWeekdays = mutableMapOf()
            curWeekends = mutableListOf()
        }
        if (d.isWeekendDay) {
            curWeekends += d
        } else {
            curWeekdays[d.dayOfWeek] = d
        }
    }

    if (curWeekdays.isNotEmpty() || curWeekends.isNotEmpty()) {
        rows += PermanenceWeekRow(weekIdx, curWeekdays.toMap(), curWeekends.toList())
    }
    return rows
}


internal fun shortWeekdayLabel(dayOfWeek: Int, lang: AppLanguage): String {
    return when (lang) {
        AppLanguage.ARABIC -> when (dayOfWeek) {
            Calendar.SUNDAY -> "أحد"
            Calendar.MONDAY -> "إثنين"
            Calendar.TUESDAY -> "ثلاثاء"
            Calendar.WEDNESDAY -> "أربعاء"
            Calendar.THURSDAY -> "خميس"
            Calendar.FRIDAY -> "جمعة"
            Calendar.SATURDAY -> "سبت"
            else -> ""
        }
        AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> when (dayOfWeek) {
            Calendar.SUNDAY -> "Dim"
            Calendar.MONDAY -> "Lun"
            Calendar.TUESDAY -> "Mar"
            Calendar.WEDNESDAY -> "Mer"
            Calendar.THURSDAY -> "Jeu"
            Calendar.FRIDAY -> "Ven"
            Calendar.SATURDAY -> "Sam"
            else -> ""
        }
        AppLanguage.ENGLISH -> when (dayOfWeek) {
            Calendar.SUNDAY -> "Sun"
            Calendar.MONDAY -> "Mon"
            Calendar.TUESDAY -> "Tue"
            Calendar.WEDNESDAY -> "Wed"
            Calendar.THURSDAY -> "Thu"
            Calendar.FRIDAY -> "Fri"
            Calendar.SATURDAY -> "Sat"
            else -> ""
        }
    }
}

internal fun compactRankBadge(rawRank: String, lang: AppLanguage): String {
    return when (PermanenceScheduler.classifyEligibleRank(rawRank)) {
        PermanenceRankCategory.MASTER_CORPORAL -> when (lang) {
            AppLanguage.ARABIC -> "ع.أول"
            AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> "C/C"
            AppLanguage.ENGLISH -> "MCpl"
        }
        PermanenceRankCategory.CORPORAL -> when (lang) {
            AppLanguage.ARABIC -> "عريف"
            AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> "Cap."
            AppLanguage.ENGLISH -> "Cpl"
        }
        PermanenceRankCategory.SOLDIER -> when (lang) {
            AppLanguage.ARABIC -> "جندي"
            AppLanguage.FRENCH, AppLanguage.TAMAZIGHT -> "Sol."
            AppLanguage.ENGLISH -> "Sld"
        }
        null -> ""
    }
}
