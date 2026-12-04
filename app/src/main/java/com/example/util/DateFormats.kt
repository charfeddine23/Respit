package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Thread-safe date formatting helpers backed by [ThreadLocal] instances
 * to avoid per-item [SimpleDateFormat] allocations during list rendering
 * and prevent concurrent mutation bugs across coroutines/workers.
 */
object DateFormats {
    private val isoDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }

    private val dateTimeMinuteFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    }

    private val fileStampFormatter = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
    }

    fun formatIsoDate(millis: Long): String {
        if (millis <= 0L) return "-"
        return isoDateFormatter.get()?.format(Date(millis)) ?: "-"
    }

    fun formatIsoDateBidiSafe(millis: Long): String {
        if (millis <= 0L) return "-"
        val formatted = isoDateFormatter.get()?.format(Date(millis)) ?: return "-"
        return "\u200E$formatted\u200E"
    }

    fun formatDateTimeMinute(millis: Long): String {
        return dateTimeMinuteFormatter.get()?.format(Date(millis)).orEmpty()
    }

    fun formatFileStamp(millis: Long): String {
        return fileStampFormatter.get()?.format(Date(millis)).orEmpty()
    }
}
