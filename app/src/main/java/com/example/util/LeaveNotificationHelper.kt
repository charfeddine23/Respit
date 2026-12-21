package com.example.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import com.example.MainActivity
import com.example.R
import com.example.data.LeaveRecord
import com.example.data.LeaveStatus
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.data.formatLeaveType
import com.example.data.formatRank
import com.example.data.formatWilaya

object LeaveNotificationHelper {
    private const val TAG = "LeaveNotificationHelper"
    const val CHANNEL_ID = "channel_leave_notifications_v1"
    const val CHANNEL_URGENT_ID = "channel_leave_urgent_v2"
    private const val GROUP_KEY_LEAVES = "com.example.RESPITE_PULSE_LEAVES"
    private const val NOTIFY_ID_SUMMARY = 90001

    private const val COLOR_CRIMSON = 0xFFEF4444.toInt()
    private const val COLOR_CRIMSON_DARK = 0xFFDC2626.toInt()
    private const val COLOR_CYAN = 0xFF06B6D4.toInt()
    private const val COLOR_BLUE = 0xFF2563EB.toInt()
    private const val COLOR_AMBER = 0xFFF59E0B.toInt()
    private const val COLOR_ORANGE = 0xFFEA580C.toInt()
    private const val COLOR_EMERALD = 0xFF10B981.toInt()
    private const val COLOR_TEAL = 0xFF059669.toInt()

    private fun stableNotificationId(personnelId: Long, slot: Int): Int {
        var z = personnelId * 0x9E3779B97F4A7C15UL.toLong() + slot.toLong() * 0xBF58476D1CE4E5B9UL.toLong()
        z = (z xor (z ushr 30)) * 0xBF58476D1CE4E5B9UL.toLong()
        z = (z xor (z ushr 27)) * 0x94D049BB133111EBUL.toLong()
        z = z xor (z ushr 31)
        val positive = (z and 0x7FFFFFFFL).toInt()
        return if (positive < 100_000) positive + 100_000 else positive
    }

    fun createNotificationChannel(context: Context, langCode: String = "ar") {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val (urgentName, urgentDesc) = when (langCode) {
                "tzm" -> "Ilɣa iḥaren (Tuɣalin & Uɛeṭṭel)" to "Ilɣa s tuzwirt i uɛeṭṭel d tuɣalin n wass-a"
                "fr" -> "Alertes Urgentes (Reprises & Retards)" to "Notifications prioritaires pour les retards et reprises du jour"
                "en" -> "Urgent Alerts (Returns & Overdue)" to "High-priority alerts for overdue returns and due today"
                else -> "التنبيهات العاجلة (الدخول والتأخر)" to "تنبيهات عالية الأولوية لحالات التأخر ومواعيد الدخول اليوم"
            }
            val urgentChannel = NotificationChannel(
                CHANNEL_URGENT_ID,
                urgentName,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = urgentDesc
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 200L, 120L, 220L)
                enableLights(true)
                lightColor = COLOR_CYAN
            }

            val (channelName, channelDesc) = when (langCode) {
                "tzm" -> "Aḍfar n yimuras d tdukkliwin" to "Ismektayen n tazwara n yimuras d tuɣalin ɣer umahil"
                "fr" -> "Suivi des Congés & Approbations" to "Rappels des départs en congé et reprises de service"
                "en" -> "Leave Reminders & Approvals" to "Reminders for leave approvals, departures, and upcoming returns"
                else -> "متابعة الإجازات والموافقات" to "تذكيرات بمواعيد الإجازات القادمة والموافقات المسجلة"
            }
            val standardChannel = NotificationChannel(
                CHANNEL_ID,
                channelName,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = channelDesc
                enableVibration(true)
                enableLights(true)
                lightColor = COLOR_EMERALD
            }

            notificationManager.createNotificationChannel(urgentChannel)
            notificationManager.createNotificationChannel(standardChannel)
        }
    }

    private fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildOccurrenceKey(
        type: String,
        personnelId: Long,
        referenceMillis: Long = 0L,
        yearMonth: String = "",
        dayOfMonth: Int = 0
    ): String = when (type) {
        "PERMANENCE_TODAY", "PERMANENCE_TOMORROW" -> {
            val slot = if (yearMonth.isNotBlank() && dayOfMonth > 0) {
                "${yearMonth}_${dayOfMonth}"
            } else {
                Personnel.toStartOfDay(referenceMillis).toString()
            }
            "$type:$slot:$personnelId"
        }
        "OVERDUE", "RETURNING_TODAY", "APPROACHING_START", "APPROACHING_RETURN" -> {
            "$type:$personnelId:${Personnel.toStartOfDay(referenceMillis)}"
        }
        else -> "$type:$personnelId"
    }

    private fun buildContentPendingIntent(
        context: Context,
        requestCode: Int,
        personnelId: Long,
        openPermanence: Boolean = false,
        occurrenceKey: String = ""
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_notifications", true)
            putExtra("personnel_id", personnelId)
            putExtra("open_permanence", openPermanence)
            if (occurrenceKey.isNotBlank()) {
                putExtra("notif_key", occurrenceKey)
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Generates a high-resolution rounded gradient status badge bitmap for the system notification shade.
     */
    private fun createStatusBadgeBitmap(
        startColor: Int,
        endColor: Int,
        glyphText: String
    ): Bitmap {
        val sizePx = 128
        val bitmap = createBitmap(sizePx, sizePx)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, sizePx.toFloat(), sizePx.toFloat(),
                startColor, endColor, Shader.TileMode.CLAMP
            )
        }
        val rect = RectF(4f, 4f, sizePx - 4f, sizePx - 4f)
        canvas.drawRoundRect(rect, 34f, 34f, bgPaint)

        // Subtle inner highlight border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = 0x55FFFFFF
        }
        canvas.drawRoundRect(RectF(6f, 6f, sizePx - 6f, sizePx - 6f), 32f, 32f, borderPaint)

        // Centered bold badge glyph or short counter
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = if (glyphText.length <= 2) 48f else 36f
        }
        val fontMetrics = textPaint.fontMetrics
        val baselineY = (sizePx / 2f) - ((fontMetrics.ascent + fontMetrics.descent) / 2f)
        canvas.drawText(glyphText, sizePx / 2f, baselineY, textPaint)

        return bitmap
    }

    private fun extractInitials(fullName: String): String {
        val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) return "RP"
        val first = parts.first().firstOrNull()?.toString() ?: ""
        return first.ifBlank { "RP" }
    }

    /**
     * Send notification when an employee's leave has been approved or updated.
     */
    fun notifyLeaveApproved(context: Context, personnel: Personnel, lang: String = "ar") {
        if (!hasNotificationPermission(context)) return
        createNotificationChannel(context, lang)
        val appLang = AppLanguage.fromCode(lang)
        val rankStr = formatRank(personnel.rank, appLang)
        val leaveTypeStr = formatLeaveType(personnel.leaveType, appLang)
        val wilayaStr = formatWilaya(personnel.wilaya, appLang, includeCode = false)

        val pendingIntent = buildContentPendingIntent(context, stableNotificationId(personnel.id, 1000), personnel.id)
        val openActionLabel = AppStrings.get("notif_action_open", appLang)

        val subText = when (appLang) {
            AppLanguage.TAMAZIGHT -> "Amuras yettwaqbel • ${personnel.totalLeaveDays} w"
            AppLanguage.FRENCH -> "Congé validé • ${personnel.totalLeaveDays} j"
            AppLanguage.ENGLISH -> "Leave Approved • ${personnel.totalLeaveDays} d"
            AppLanguage.ARABIC -> "موافقة إجازة • ${personnel.totalLeaveDays} يوم"
        }

        val displayName = personnel.getLocalizedName(appLang)
        val title = when (appLang) {
            AppLanguage.TAMAZIGHT, AppLanguage.FRENCH, AppLanguage.ENGLISH -> "$rankStr • $displayName"
            AppLanguage.ARABIC -> "$rankStr: $displayName"
        }

        val summaryLine = when (appLang) {
            AppLanguage.TAMAZIGHT -> "$leaveTypeStr (${personnel.totalLeaveDays} w) — Tazwara ${personnel.formattedStartDate}"
            AppLanguage.FRENCH -> "$leaveTypeStr (${personnel.totalLeaveDays} j) — Départ le ${personnel.formattedStartDate}"
            AppLanguage.ENGLISH -> "$leaveTypeStr (${personnel.totalLeaveDays} d) — Starts ${personnel.formattedStartDate}"
            AppLanguage.ARABIC -> "اعتماد $leaveTypeStr مدتها (${personnel.totalLeaveDays}) يوم ابتداءً من ${personnel.formattedStartDate}"
        }

        val expandedBody = when (appLang) {
            AppLanguage.TAMAZIGHT -> "$leaveTypeStr • Tanzagt : ${personnel.totalLeaveDays} n wussan\nSeg ${personnel.formattedStartDate} ar ${personnel.formattedReturnDate}\nTawilayt : $wilayaStr"
            AppLanguage.FRENCH -> "$leaveTypeStr • Durée : ${personnel.totalLeaveDays} jours\nDu ${personnel.formattedStartDate} au ${personnel.formattedReturnDate}\nDestination : $wilayaStr"
            AppLanguage.ENGLISH -> "$leaveTypeStr • Duration: ${personnel.totalLeaveDays} days\nFrom ${personnel.formattedStartDate} to ${personnel.formattedReturnDate}\nDestination: $wilayaStr"
            AppLanguage.ARABIC -> "• النوع: $leaveTypeStr (${personnel.totalLeaveDays} يوم)\n• الفترة: ${personnel.formattedStartDate} ← ${personnel.formattedReturnDate}\n• الولاية: $wilayaStr"
        }

        val badgeBitmap = createStatusBadgeBitmap(COLOR_EMERALD, COLOR_TEAL, "✓")

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_pulse)
            .setLargeIcon(badgeBitmap)
            .setColor(COLOR_EMERALD)
            .setSubText(subText)
            .setContentTitle(title)
            .setContentText(summaryLine)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(expandedBody)
                    .setSummaryText(AppStrings.get("app_title", appLang))
            )
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setGroup(GROUP_KEY_LEAVES)
            .setContentIntent(pendingIntent)
            .addAction(0, openActionLabel, pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(stableNotificationId(personnel.id, 5000), notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing POST_NOTIFICATIONS permission for test alert", e)
        }
    }

    fun checkDailyAlerts(
        context: Context,
        personnelList: List<Personnel>,
        permanenceAssignments: List<PermanenceAssignment> = emptyList(),
        scopedPersonnelId: Long? = null,
        allKnownIds: Collection<Long> = personnelList.map { it.id },
        lang: String = "ar",
        nowMillis: Long = System.currentTimeMillis(),
        alreadyDispatchedKeys: Set<String> = emptySet(),
        viewedKeys: Set<String> = emptySet(),
        onDispatchedKeys: (Set<String>) -> Unit = {},
        leaveRecords: List<LeaveRecord> = emptyList()
    ): Int {
        val scopedList = when {
            scopedPersonnelId != null && scopedPersonnelId > 0L -> {
                cancelNotificationsExceptPersonnel(context, scopedPersonnelId, allKnownIds)
                personnelList.filter { it.id == scopedPersonnelId }
            }
            scopedPersonnelId != null -> {
                cancelAllPersonnelNotifications(context, allKnownIds)
                emptyList()
            }
            else -> personnelList
        }

        val blockedKeys = alreadyDispatchedKeys + viewedKeys
        val newlyDispatched = linkedSetOf<String>()

        var count = checkApproachingLeaves(
            context = context,
            list = scopedList,
            lang = lang,
            nowMillis = nowMillis,
            alreadyDispatchedKeys = blockedKeys,
            viewedKeys = viewedKeys,
            onDispatchedKeys = { newlyDispatched.addAll(it) },
            leaveRecords = leaveRecords
        )
        if (!hasNotificationPermission(context)) {
            if (newlyDispatched.isNotEmpty()) onDispatchedKeys(newlyDispatched)
            return count
        }
        createNotificationChannel(context, lang)

        val appLang = AppLanguage.fromCode(lang)
        val today = Personnel.toStartOfDay(nowMillis)
        val scopedMap = scopedList.associateBy { it.id }

        permanenceAssignments.forEach { assignment ->
            val person = scopedMap[assignment.personnelId] ?: return@forEach
            if (person.isDeleted) return@forEach
            val shiftDay = Personnel.toStartOfDay(assignment.dateMillis)
            val daysUntilShift = Personnel.signedDaysBetween(today, shiftDay)
            if (daysUntilShift in 0L..1L) {
                val isToday = daysUntilShift == 0L
                val key = buildOccurrenceKey(
                    type = if (isToday) "PERMANENCE_TODAY" else "PERMANENCE_TOMORROW",
                    personnelId = person.id,
                    referenceMillis = assignment.dateMillis,
                    yearMonth = assignment.yearMonth,
                    dayOfMonth = assignment.dayOfMonth
                )
                if (key !in blockedKeys) {
                    sendPermanenceShiftNotification(context, person, assignment, isToday, appLang, key)
                    newlyDispatched.add(key)
                    count++
                }
            }
        }

        if (newlyDispatched.isNotEmpty()) {
            onDispatchedKeys(newlyDispatched)
        }
        return count
    }

    /**
     * Check personnel list for overdue, returning today, approaching returns, and upcoming leaves.
     * Dispatches rich visual status-bar notifications + bundled InboxStyle summary when 2+ alerts fire.
     */
    fun checkApproachingLeaves(
        context: Context,
        list: List<Personnel>,
        lang: String = "ar",
        nowMillis: Long = System.currentTimeMillis(),
        alreadyDispatchedKeys: Set<String> = emptySet(),
        viewedKeys: Set<String> = emptySet(),
        onDispatchedKeys: (Set<String>) -> Unit = {},
        leaveRecords: List<LeaveRecord> = emptyList()
    ): Int {
        if (!hasNotificationPermission(context)) return 0
        createNotificationChannel(context, lang)

        val appLang = AppLanguage.fromCode(lang)
        val today = Personnel.toStartOfDay(nowMillis)
        val summaryLines = mutableListOf<String>()
        val blockedKeys = alreadyDispatchedKeys + viewedKeys
        val newlyDispatched = linkedSetOf<String>()

        list.forEach { p ->
            val hasValidDates = p.startDateMillis > 0L && p.returnDateMillis > 0L
            val startDay = if (hasValidDates) Personnel.toStartOfDay(p.startDateMillis) else 0L
            val returnDay = if (hasValidDates) Personnel.toStartOfDay(p.returnDateMillis) else 0L
            val daysUntilStart = if (hasValidDates) Personnel.signedDaysBetween(today, startDay) else Long.MIN_VALUE
            val daysUntilReturn = if (hasValidDates) Personnel.signedDaysBetween(today, returnDay) else Long.MIN_VALUE

            when {
                !p.isReturnedToDuty && p.status == LeaveStatus.OVERDUE -> {
                    val key = buildOccurrenceKey("OVERDUE", p.id, p.returnDateMillis)
                    if (key !in blockedKeys) {
                        sendOverdueNotification(context, p, appLang, key)
                        newlyDispatched.add(key)
                        summaryLines.add("${formatRank(p.rank, appLang)} ${p.getLocalizedName(appLang)} — +${p.daysOverdue}d")
                    }
                }
                !p.isReturnedToDuty && p.status == LeaveStatus.RETURNING_TODAY -> {
                    val key = buildOccurrenceKey("RETURNING_TODAY", p.id, p.returnDateMillis)
                    if (key !in blockedKeys) {
                        sendReturningTodayNotification(context, p, appLang, key)
                        newlyDispatched.add(key)
                        summaryLines.add("${formatRank(p.rank, appLang)} ${p.getLocalizedName(appLang)} — ${p.formattedReturnDate}")
                    }
                }
                hasValidDates && !p.isReturnedToDuty && daysUntilStart in 0..2 && today <= startDay -> {
                    val key = buildOccurrenceKey("APPROACHING_START", p.id, p.startDateMillis)
                    if (key !in blockedKeys) {
                        sendApproachingStartNotification(context, p, daysUntilStart, appLang, key)
                        newlyDispatched.add(key)
                        summaryLines.add("${formatRank(p.rank, appLang)} ${p.getLocalizedName(appLang)} — ${p.formattedStartDate}")
                    }
                }
                hasValidDates && !p.isReturnedToDuty && daysUntilReturn in 1..2 -> {
                    val key = buildOccurrenceKey("APPROACHING_RETURN", p.id, p.returnDateMillis)
                    if (key !in blockedKeys) {
                        sendApproachingReturnNotification(context, p, daysUntilReturn, appLang, key)
                        newlyDispatched.add(key)
                        summaryLines.add("${formatRank(p.rank, appLang)} ${p.getLocalizedName(appLang)} — ${p.formattedReturnDate}")
                    }
                }
            }

            if (leaveRecords.isNotEmpty() && !p.isDeleted) {
                Personnel.findUpcomingScheduledLeaves(p, leaveRecords, nowMillis).forEach { rec ->
                    val rStart = Personnel.toStartOfDay(rec.startDateMillis)
                    val daysToScheduled = Personnel.signedDaysBetween(today, rStart)
                    if (daysToScheduled in 1..2) {
                        val key = buildOccurrenceKey("APPROACHING_START", p.id, rec.startDateMillis)
                        if (key !in blockedKeys && key !in newlyDispatched) {
                            val previewPerson = p.copy(
                                leaveType = rec.leaveType,
                                startDateMillis = rec.startDateMillis,
                                returnDateMillis = rec.returnDateMillis
                            )
                            sendApproachingStartNotification(context, previewPerson, daysToScheduled, appLang, key)
                            newlyDispatched.add(key)
                            summaryLines.add("${formatRank(p.rank, appLang)} ${p.getLocalizedName(appLang)} — ${previewPerson.formattedStartDate}")
                        }
                    }
                }
            }
        }

        if (summaryLines.size >= 2) {
            postSummaryNotification(context, summaryLines, appLang)
        }
        if (newlyDispatched.isNotEmpty()) {
            onDispatchedKeys(newlyDispatched)
        }

        return summaryLines.size
    }

    private fun postSummaryNotification(
        context: Context,
        lines: List<String>,
        appLang: AppLanguage
    ) {
        val pendingIntent = buildContentPendingIntent(context, NOTIFY_ID_SUMMARY, -1L)
        val inboxStyle = NotificationCompat.InboxStyle()
        lines.take(5).forEach { inboxStyle.addLine(it) }

        val title = when (appLang) {
            AppLanguage.TAMAZIGHT -> "${lines.size} n yilɣa n yimuras urmiden"
            AppLanguage.FRENCH -> "${lines.size} alertes de congés actives"
            AppLanguage.ENGLISH -> "${lines.size} active leave alerts"
            AppLanguage.ARABIC -> "${lines.size} تنبيهات إجازات نشطة"
        }
        inboxStyle.setBigContentTitle(title)
        inboxStyle.setSummaryText(AppStrings.get("app_title", appLang))

        val summaryNotification = NotificationCompat.Builder(context, CHANNEL_URGENT_ID)
            .setSmallIcon(R.drawable.ic_notif_pulse)
            .setColor(COLOR_CYAN)
            .setContentTitle(title)
            .setContentText(lines.firstOrNull().orEmpty())
            .setStyle(inboxStyle)
            .setGroup(GROUP_KEY_LEAVES)
            .setGroupSummary(true)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFY_ID_SUMMARY, summaryNotification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing POST_NOTIFICATIONS permission for summary alert", e)
        }
    }

    private fun sendOverdueNotification(
        context: Context,
        personnel: Personnel,
        appLang: AppLanguage,
        occurrenceKey: String
    ) {
        val rankStr = formatRank(personnel.rank, appLang)
        val wilayaStr = formatWilaya(personnel.wilaya, appLang, includeCode = false)
        val pendingIntent = buildContentPendingIntent(
            context = context,
            requestCode = stableNotificationId(personnel.id, 6000),
            personnelId = personnel.id,
            occurrenceKey = occurrenceKey
        )
        val openActionLabel = AppStrings.get("notif_action_open", appLang)

        val subText = when (appLang) {
            AppLanguage.TAMAZIGHT -> "Aɛeṭṭel • +${personnel.daysOverdue}w"
            AppLanguage.FRENCH -> "Retard critique • +${personnel.daysOverdue}j"
            AppLanguage.ENGLISH -> "Overdue Return • +${personnel.daysOverdue}d"
            AppLanguage.ARABIC -> "تأخر عن الدخول • +${personnel.daysOverdue} يوم"
        }

        val displayName = personnel.getLocalizedName(appLang)
        val title = when (appLang) {
            AppLanguage.TAMAZIGHT, AppLanguage.FRENCH, AppLanguage.ENGLISH -> "$rankStr • $displayName"
            AppLanguage.ARABIC -> "$rankStr: $displayName"
        }

        val summary = when (appLang) {
            AppLanguage.TAMAZIGHT -> "Aɛeṭṭel n ${personnel.daysOverdue} n wass/wussan • Tuɣalin : ${personnel.formattedReturnDate}"
            AppLanguage.FRENCH -> "Retard de ${personnel.daysOverdue} jour(s) • Reprise prévue : ${personnel.formattedReturnDate}"
            AppLanguage.ENGLISH -> "Overdue by ${personnel.daysOverdue} day(s) • Scheduled: ${personnel.formattedReturnDate}"
            AppLanguage.ARABIC -> "تأخر عن موعد الدخول المقرر (${personnel.formattedReturnDate}) بـ (${personnel.daysOverdue}) يوم"
        }

        val body = when (appLang) {
            AppLanguage.TAMAZIGHT -> "Aɛeṭṭel n tuɣalin : +${personnel.daysOverdue} n wussan\nAzemz yettwaɣlen : ${personnel.formattedReturnDate}\nTawilayt : $wilayaStr"
            AppLanguage.FRENCH -> "Retard de reprise : +${personnel.daysOverdue} jour(s)\nDate prévue : ${personnel.formattedReturnDate}\nWilaya : $wilayaStr"
            AppLanguage.ENGLISH -> "Overdue by +${personnel.daysOverdue} day(s)\nScheduled return: ${personnel.formattedReturnDate}\nProvince: $wilayaStr"
            AppLanguage.ARABIC -> "• الوضعية: متأخر عن استئناف العمل (+${personnel.daysOverdue} يوم)\n• الموعد المقرر: ${personnel.formattedReturnDate}\n• الولاية: $wilayaStr"
        }

        val badgeBitmap = createStatusBadgeBitmap(
            COLOR_CRIMSON,
            COLOR_CRIMSON_DARK,
            "!${personnel.daysOverdue}"
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_URGENT_ID)
            .setSmallIcon(R.drawable.ic_notif_pulse)
            .setLargeIcon(badgeBitmap)
            .setColor(COLOR_CRIMSON)
            .setSubText(subText)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(body)
                    .setSummaryText(AppStrings.get("app_title", appLang))
            )
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setGroup(GROUP_KEY_LEAVES)
            .setContentIntent(pendingIntent)
            .addAction(0, openActionLabel, pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(stableNotificationId(personnel.id, 40000), notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing POST_NOTIFICATIONS permission for overdue alert", e)
        }
    }

    private fun sendApproachingStartNotification(
        context: Context,
        personnel: Personnel,
        daysUntilStart: Long,
        appLang: AppLanguage,
        occurrenceKey: String
    ) {
        val rankStr = formatRank(personnel.rank, appLang)
        val leaveTypeStr = formatLeaveType(personnel.leaveType, appLang)
        val wilayaStr = formatWilaya(personnel.wilaya, appLang, includeCode = false)
        val pendingIntent = buildContentPendingIntent(
            context = context,
            requestCode = stableNotificationId(personnel.id, 2000),
            personnelId = personnel.id,
            occurrenceKey = occurrenceKey
        )
        val openActionLabel = AppStrings.get("notif_action_open", appLang)

        val timeText = when (daysUntilStart) {
            0L -> when (appLang) {
                AppLanguage.TAMAZIGHT -> "Ass-a"
                AppLanguage.FRENCH -> "Aujourd'hui"
                AppLanguage.ENGLISH -> "Today"
                AppLanguage.ARABIC -> "اليوم"
            }
            1L -> when (appLang) {
                AppLanguage.TAMAZIGHT -> "Azekka"
                AppLanguage.FRENCH -> "Demain"
                AppLanguage.ENGLISH -> "Tomorrow"
                AppLanguage.ARABIC -> "غداً"
            }
            else -> when (appLang) {
                AppLanguage.TAMAZIGHT -> "Deg $daysUntilStart n wussan"
                AppLanguage.FRENCH -> "Dans $daysUntilStart jours"
                AppLanguage.ENGLISH -> "In $daysUntilStart days"
                AppLanguage.ARABIC -> if (daysUntilStart == 2L) "خلال يومين" else "خلال $daysUntilStart أيام"
            }
        }

        val subText = when (appLang) {
            AppLanguage.TAMAZIGHT -> "Tazwara • $timeText"
            AppLanguage.FRENCH -> "Départ • $timeText"
            AppLanguage.ENGLISH -> "Departure • $timeText"
            AppLanguage.ARABIC -> "انطلاق إجازة • $timeText"
        }

        val displayName = personnel.getLocalizedName(appLang)
        val title = when (appLang) {
            AppLanguage.TAMAZIGHT, AppLanguage.FRENCH, AppLanguage.ENGLISH -> "$rankStr • $displayName"
            AppLanguage.ARABIC -> "$rankStr: $displayName"
        }

        val summary = when (appLang) {
            AppLanguage.TAMAZIGHT -> "Tazwara n $leaveTypeStr ($timeText - ${personnel.formattedStartDate})"
            AppLanguage.FRENCH -> "Départ en $leaveTypeStr ($timeText - ${personnel.formattedStartDate})"
            AppLanguage.ENGLISH -> "Starts $leaveTypeStr ($timeText - ${personnel.formattedStartDate})"
            AppLanguage.ARABIC -> "يبدأ $leaveTypeStr ($timeText - ${personnel.formattedStartDate})"
        }

        val body = when (appLang) {
            AppLanguage.TAMAZIGHT -> "Anaw : $leaveTypeStr ($timeText)\nSeg ${personnel.formattedStartDate} ar ${personnel.formattedReturnDate}\nTawilayt : $wilayaStr"
            AppLanguage.FRENCH -> "Type : $leaveTypeStr ($timeText)\nDu ${personnel.formattedStartDate} au ${personnel.formattedReturnDate}\nWilaya : $wilayaStr"
            AppLanguage.ENGLISH -> "Type: $leaveTypeStr ($timeText)\nFrom ${personnel.formattedStartDate} to ${personnel.formattedReturnDate}\nProvince: $wilayaStr"
            AppLanguage.ARABIC -> "• النوع: $leaveTypeStr ($timeText)\n• الفترة: ${personnel.formattedStartDate} ← ${personnel.formattedReturnDate}\n• الولاية: $wilayaStr"
        }

        val badgeBitmap = createStatusBadgeBitmap(COLOR_EMERALD, COLOR_CYAN, extractInitials(displayName))

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_pulse)
            .setLargeIcon(badgeBitmap)
            .setColor(COLOR_EMERALD)
            .setSubText(subText)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(body)
                    .setSummaryText(AppStrings.get("app_title", appLang))
            )
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setGroup(GROUP_KEY_LEAVES)
            .setContentIntent(pendingIntent)
            .addAction(0, openActionLabel, pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(stableNotificationId(personnel.id, 10000), notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing POST_NOTIFICATIONS permission for approaching start alert", e)
        }
    }

    private fun sendReturningTodayNotification(
        context: Context,
        personnel: Personnel,
        appLang: AppLanguage,
        occurrenceKey: String
    ) {
        val rankStr = formatRank(personnel.rank, appLang)
        val wilayaStr = formatWilaya(personnel.wilaya, appLang, includeCode = false)
        val pendingIntent = buildContentPendingIntent(
            context = context,
            requestCode = stableNotificationId(personnel.id, 3000),
            personnelId = personnel.id,
            occurrenceKey = occurrenceKey
        )
        val openActionLabel = AppStrings.get("notif_action_open", appLang)

        val subText = when (appLang) {
            AppLanguage.TAMAZIGHT -> "Tuɣalin ass-a"
            AppLanguage.FRENCH -> "Reprise aujourd'hui"
            AppLanguage.ENGLISH -> "Return Today"
            AppLanguage.ARABIC -> "الدخول اليوم"
        }

        val displayName = personnel.getLocalizedName(appLang)
        val title = when (appLang) {
            AppLanguage.TAMAZIGHT, AppLanguage.FRENCH, AppLanguage.ENGLISH -> "$rankStr • $displayName"
            AppLanguage.ARABIC -> "$rankStr: $displayName"
        }

        val summary = when (appLang) {
            AppLanguage.TAMAZIGHT -> "Tuɣalin ɣer umahil ass-a ($wilayaStr)"
            AppLanguage.FRENCH -> "Reprise du service prévue aujourd'hui ($wilayaStr)"
            AppLanguage.ENGLISH -> "Scheduled to resume duty today ($wilayaStr)"
            AppLanguage.ARABIC -> "موعد الالتحاق واستئناف الخدمة اليوم ($wilayaStr)"
        }

        val body = when (appLang) {
            AppLanguage.TAMAZIGHT -> "Tuɣalin tettwasɣel ass-a (${personnel.formattedReturnDate})\nTanzagt : ${personnel.totalLeaveDays} w\nTawilayt : $wilayaStr"
            AppLanguage.FRENCH -> "Reprise prévue aujourd'hui (${personnel.formattedReturnDate})\nDurée effectuée : ${personnel.totalLeaveDays} j\nWilaya : $wilayaStr"
            AppLanguage.ENGLISH -> "Scheduled return today (${personnel.formattedReturnDate})\nLeave duration: ${personnel.totalLeaveDays} d\nProvince: $wilayaStr"
            AppLanguage.ARABIC -> "• التنبيه: موعد الدخول واستئناف العمل اليوم (${personnel.formattedReturnDate})\n• مدة الإجازة: ${personnel.totalLeaveDays} يوم\n• الولاية: $wilayaStr"
        }

        val badgeBitmap = createStatusBadgeBitmap(COLOR_CYAN, COLOR_BLUE, "0")

        val notification = NotificationCompat.Builder(context, CHANNEL_URGENT_ID)
            .setSmallIcon(R.drawable.ic_notif_pulse)
            .setLargeIcon(badgeBitmap)
            .setColor(COLOR_CYAN)
            .setSubText(subText)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(body)
                    .setSummaryText(AppStrings.get("app_title", appLang))
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setGroup(GROUP_KEY_LEAVES)
            .setContentIntent(pendingIntent)
            .addAction(0, openActionLabel, pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(stableNotificationId(personnel.id, 20000), notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing POST_NOTIFICATIONS permission for return today alert", e)
        }
    }

    private fun sendApproachingReturnNotification(
        context: Context,
        personnel: Personnel,
        daysUntilReturn: Long,
        appLang: AppLanguage,
        occurrenceKey: String
    ) {
        val rankStr = formatRank(personnel.rank, appLang)
        val wilayaStr = formatWilaya(personnel.wilaya, appLang, includeCode = false)
        val pendingIntent = buildContentPendingIntent(
            context = context,
            requestCode = stableNotificationId(personnel.id, 4000),
            personnelId = personnel.id,
            occurrenceKey = occurrenceKey
        )
        val openActionLabel = AppStrings.get("notif_action_open", appLang)

        val subText = when (appLang) {
            AppLanguage.TAMAZIGHT -> "Tuɣalin deg ${daysUntilReturn}w"
            AppLanguage.FRENCH -> "Reprise dans ${daysUntilReturn}j"
            AppLanguage.ENGLISH -> "Returns in ${daysUntilReturn}d"
            AppLanguage.ARABIC -> if (daysUntilReturn == 1L) "الدخول غداً" else "الدخول خلال يومين"
        }

        val displayName = personnel.getLocalizedName(appLang)
        val title = when (appLang) {
            AppLanguage.TAMAZIGHT, AppLanguage.FRENCH, AppLanguage.ENGLISH -> "$rankStr • $displayName"
            AppLanguage.ARABIC -> "$rankStr: $displayName"
        }

        val summary = when (appLang) {
            AppLanguage.TAMAZIGHT -> "Tuɣalin deg $daysUntilReturn n wass/wussan • ${personnel.formattedReturnDate}"
            AppLanguage.FRENCH -> "Reprise dans $daysUntilReturn jour(s) • ${personnel.formattedReturnDate}"
            AppLanguage.ENGLISH -> "Returns in $daysUntilReturn day(s) • ${personnel.formattedReturnDate}"
            AppLanguage.ARABIC -> "بقي ($daysUntilReturn) يوم على استئناف الخدمة (${personnel.formattedReturnDate})"
        }

        val body = when (appLang) {
            AppLanguage.TAMAZIGHT -> "Tagara n yimuras teqreb : deg $daysUntilReturn n wussan\nAzemz n tuɣalin : ${personnel.formattedReturnDate}\nTawilayt : $wilayaStr"
            AppLanguage.FRENCH -> "Fin de congé imminente : dans $daysUntilReturn jour(s)\nDate de reprise : ${personnel.formattedReturnDate}\nWilaya : $wilayaStr"
            AppLanguage.ENGLISH -> "Return approaching: in $daysUntilReturn day(s)\nReturn date: ${personnel.formattedReturnDate}\nProvince: $wilayaStr"
            AppLanguage.ARABIC -> "• المتبقي: $daysUntilReturn يوم على موعد الدخول\n• تاريخ الدخول: ${personnel.formattedReturnDate}\n• الولاية: $wilayaStr"
        }

        val badgeBitmap = createStatusBadgeBitmap(COLOR_AMBER, COLOR_ORANGE, "${daysUntilReturn}d")

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_pulse)
            .setLargeIcon(badgeBitmap)
            .setColor(COLOR_AMBER)
            .setSubText(subText)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(body)
                    .setSummaryText(AppStrings.get("app_title", appLang))
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setGroup(GROUP_KEY_LEAVES)
            .setContentIntent(pendingIntent)
            .addAction(0, openActionLabel, pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(stableNotificationId(personnel.id, 30000), notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing POST_NOTIFICATIONS permission for approaching return alert", e)
        }
    }

    private fun sendPermanenceShiftNotification(
        context: Context,
        personnel: Personnel,
        assignment: PermanenceAssignment,
        isToday: Boolean,
        appLang: AppLanguage,
        occurrenceKey: String
    ) {
        val rankStr = formatRank(personnel.rank, appLang)
        val displayName = personnel.getLocalizedName(appLang)
        val dateStr = DateFormats.formatIsoDate(assignment.dateMillis)
        val notifOffset = if (isToday) 50000 else 60000
        val pendingIntent = buildContentPendingIntent(
            context = context,
            requestCode = stableNotificationId(personnel.id, notifOffset),
            personnelId = personnel.id,
            openPermanence = true,
            occurrenceKey = occurrenceKey
        )
        val openActionLabel = AppStrings.get("notif_action_open", appLang)

        val subText = when {
            isToday && appLang == AppLanguage.TAMAZIGHT -> "Taɛessast ass-a"
            isToday && appLang == AppLanguage.FRENCH -> "Permanence aujourd'hui"
            isToday && appLang == AppLanguage.ENGLISH -> "Permanence Today"
            isToday -> "خفارة اليوم"
            appLang == AppLanguage.TAMAZIGHT -> "Taɛessast azekka"
            appLang == AppLanguage.FRENCH -> "Permanence demain"
            appLang == AppLanguage.ENGLISH -> "Permanence Tomorrow"
            else -> "خفارة غداً"
        }

        val title = when (appLang) {
            AppLanguage.TAMAZIGHT, AppLanguage.FRENCH, AppLanguage.ENGLISH -> "$rankStr • $displayName"
            AppLanguage.ARABIC -> "$rankStr: $displayName"
        }

        val body = when {
            isToday && appLang == AppLanguage.TAMAZIGHT -> "Taɛessast n tnarit ass-a ($dateStr)."
            isToday && appLang == AppLanguage.FRENCH -> "Permanence de bureau assignée aujourd'hui ($dateStr)."
            isToday && appLang == AppLanguage.ENGLISH -> "Assigned office permanence duty today ($dateStr)."
            isToday -> "لديك نوبة خفارة المكتب اليوم ($dateStr)."
            appLang == AppLanguage.TAMAZIGHT -> "Taɛessast n tnarit azekka ($dateStr)."
            appLang == AppLanguage.FRENCH -> "Permanence de bureau prévue demain ($dateStr)."
            appLang == AppLanguage.ENGLISH -> "Scheduled for office permanence tomorrow ($dateStr)."
            else -> "تذكير مسبق: نوبة خفارة المكتب غداً ($dateStr)."
        }

        val badgeBitmap = createStatusBadgeBitmap(COLOR_BLUE, COLOR_CYAN, if (isToday) "P0" else "P1")
        val channel = if (isToday) CHANNEL_URGENT_ID else CHANNEL_ID

        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notif_pulse)
            .setLargeIcon(badgeBitmap)
            .setColor(COLOR_BLUE)
            .setSubText(subText)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .bigText(body)
                    .setSummaryText(AppStrings.get("app_title", appLang))
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setGroup(GROUP_KEY_LEAVES)
            .setContentIntent(pendingIntent)
            .addAction(0, openActionLabel, pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(stableNotificationId(personnel.id, notifOffset), notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing POST_NOTIFICATIONS permission for permanence alert", e)
        }
    }

    fun cancelNotificationsForPersonnelId(context: Context, personnelId: Long) {
        if (personnelId <= 0L) return
        val nm = NotificationManagerCompat.from(context)
        listOf(5000, 10000, 20000, 30000, 40000, 50000, 60000).forEach { offset ->
            val notifId = stableNotificationId(personnelId, offset)
            runCatching { nm.cancel(notifId) }
                .onFailure { Log.w(TAG, "Failed to cancel notification id=$notifId", it) }
        }
    }

    fun cancelNotificationsExceptPersonnel(
        context: Context,
        keepPersonnelId: Long,
        allKnownPersonnelIds: Collection<Long>
    ) {
        val nm = NotificationManagerCompat.from(context)
        runCatching { nm.cancel(NOTIFY_ID_SUMMARY) }
            .onFailure { Log.w(TAG, "Failed to cancel summary notification", it) }
        allKnownPersonnelIds.forEach { id ->
            if (id != keepPersonnelId) {
                cancelNotificationsForPersonnelId(context, id)
            }
        }
    }

    fun cancelAllPersonnelNotifications(
        context: Context,
        allKnownPersonnelIds: Collection<Long>
    ) {
        val nm = NotificationManagerCompat.from(context)
        runCatching { nm.cancel(NOTIFY_ID_SUMMARY) }
            .onFailure { Log.w(TAG, "Failed to cancel summary notification", it) }
        allKnownPersonnelIds.forEach { id ->
            cancelNotificationsForPersonnelId(context, id)
        }
    }
}
