package com.example.util

import android.content.Context
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.R
import com.example.data.PermanenceAssignment
import com.example.data.Personnel
import com.example.data.formatLeaveType
import com.example.data.formatRank
import com.example.data.formatWilaya

internal fun postSummaryNotification(
    context: Context,
    lines: List<String>,
    appLang: AppLanguage
) {
    val pendingIntent = LeaveNotificationHelper.buildContentPendingIntent(
        context,
        LeaveNotificationHelper.NOTIFY_ID_SUMMARY,
        -1L
    )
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

    val summaryNotification = NotificationCompat.Builder(context, LeaveNotificationHelper.CHANNEL_URGENT_ID)
        .setSmallIcon(R.drawable.ic_notif_pulse)
        .setColor(LeaveNotificationHelper.COLOR_CYAN)
        .setContentTitle(title)
        .setContentText(lines.firstOrNull().orEmpty())
        .setStyle(inboxStyle)
        .setGroup(LeaveNotificationHelper.GROUP_KEY_LEAVES)
        .setGroupSummary(true)
        .setContentIntent(pendingIntent)
        .setAutoCancel(true)
        .build()

    try {
        NotificationManagerCompat.from(context)
            .notify(LeaveNotificationHelper.NOTIFY_ID_SUMMARY, summaryNotification)
    } catch (e: SecurityException) {
        Log.w(LeaveNotificationHelper.TAG, "Missing POST_NOTIFICATIONS permission for summary alert", e)
    }
}

internal fun sendOverdueNotification(
    context: Context,
    personnel: Personnel,
    appLang: AppLanguage,
    occurrenceKey: String
) {
    val rankStr = formatRank(personnel.rank, appLang)
    val wilayaStr = formatWilaya(personnel.wilaya, appLang, includeCode = false)
    val pendingIntent = LeaveNotificationHelper.buildContentPendingIntent(
        context = context,
        requestCode = LeaveNotificationHelper.stableNotificationId(personnel.id, 6000),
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

    val badgeBitmap = LeaveNotificationHelper.createStatusBadgeBitmap(
        LeaveNotificationHelper.COLOR_CRIMSON,
        LeaveNotificationHelper.COLOR_CRIMSON_DARK,
        "!${personnel.daysOverdue}"
    )

    val notification = NotificationCompat.Builder(context, LeaveNotificationHelper.CHANNEL_URGENT_ID)
        .setSmallIcon(R.drawable.ic_notif_pulse)
        .setLargeIcon(badgeBitmap)
        .setColor(LeaveNotificationHelper.COLOR_CRIMSON)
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
        .setGroup(LeaveNotificationHelper.GROUP_KEY_LEAVES)
        .setContentIntent(pendingIntent)
        .addAction(0, openActionLabel, pendingIntent)
        .setAutoCancel(true)
        .build()

    try {
        NotificationManagerCompat.from(context)
            .notify(LeaveNotificationHelper.stableNotificationId(personnel.id, 40000), notification)
    } catch (e: SecurityException) {
        Log.w(LeaveNotificationHelper.TAG, "Missing POST_NOTIFICATIONS permission for overdue alert", e)
    }
}

internal fun sendApproachingStartNotification(
    context: Context,
    personnel: Personnel,
    daysUntilStart: Long,
    appLang: AppLanguage,
    occurrenceKey: String
) {
    val rankStr = formatRank(personnel.rank, appLang)
    val leaveTypeStr = formatLeaveType(personnel.leaveType, appLang)
    val wilayaStr = formatWilaya(personnel.wilaya, appLang, includeCode = false)
    val pendingIntent = LeaveNotificationHelper.buildContentPendingIntent(
        context = context,
        requestCode = LeaveNotificationHelper.stableNotificationId(personnel.id, 2000),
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

    val badgeBitmap = LeaveNotificationHelper.createStatusBadgeBitmap(
        LeaveNotificationHelper.COLOR_EMERALD,
        LeaveNotificationHelper.COLOR_CYAN,
        LeaveNotificationHelper.extractInitials(displayName)
    )

    val notification = NotificationCompat.Builder(context, LeaveNotificationHelper.CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notif_pulse)
        .setLargeIcon(badgeBitmap)
        .setColor(LeaveNotificationHelper.COLOR_EMERALD)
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
        .setGroup(LeaveNotificationHelper.GROUP_KEY_LEAVES)
        .setContentIntent(pendingIntent)
        .addAction(0, openActionLabel, pendingIntent)
        .setAutoCancel(true)
        .build()

    try {
        NotificationManagerCompat.from(context)
            .notify(LeaveNotificationHelper.stableNotificationId(personnel.id, 10000), notification)
    } catch (e: SecurityException) {
        Log.w(LeaveNotificationHelper.TAG, "Missing POST_NOTIFICATIONS permission for approaching start alert", e)
    }
}

internal fun sendReturningTodayNotification(
    context: Context,
    personnel: Personnel,
    appLang: AppLanguage,
    occurrenceKey: String
) {
    val rankStr = formatRank(personnel.rank, appLang)
    val wilayaStr = formatWilaya(personnel.wilaya, appLang, includeCode = false)
    val pendingIntent = LeaveNotificationHelper.buildContentPendingIntent(
        context = context,
        requestCode = LeaveNotificationHelper.stableNotificationId(personnel.id, 3000),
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

    val badgeBitmap = LeaveNotificationHelper.createStatusBadgeBitmap(
        LeaveNotificationHelper.COLOR_CYAN,
        LeaveNotificationHelper.COLOR_BLUE,
        "0"
    )

    val notification = NotificationCompat.Builder(context, LeaveNotificationHelper.CHANNEL_URGENT_ID)
        .setSmallIcon(R.drawable.ic_notif_pulse)
        .setLargeIcon(badgeBitmap)
        .setColor(LeaveNotificationHelper.COLOR_CYAN)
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
        .setGroup(LeaveNotificationHelper.GROUP_KEY_LEAVES)
        .setContentIntent(pendingIntent)
        .addAction(0, openActionLabel, pendingIntent)
        .setAutoCancel(true)
        .build()

    try {
        NotificationManagerCompat.from(context)
            .notify(LeaveNotificationHelper.stableNotificationId(personnel.id, 20000), notification)
    } catch (e: SecurityException) {
        Log.w(LeaveNotificationHelper.TAG, "Missing POST_NOTIFICATIONS permission for return today alert", e)
    }
}

internal fun sendApproachingReturnNotification(
    context: Context,
    personnel: Personnel,
    daysUntilReturn: Long,
    appLang: AppLanguage,
    occurrenceKey: String
) {
    val rankStr = formatRank(personnel.rank, appLang)
    val wilayaStr = formatWilaya(personnel.wilaya, appLang, includeCode = false)
    val pendingIntent = LeaveNotificationHelper.buildContentPendingIntent(
        context = context,
        requestCode = LeaveNotificationHelper.stableNotificationId(personnel.id, 4000),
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

    val badgeBitmap = LeaveNotificationHelper.createStatusBadgeBitmap(
        LeaveNotificationHelper.COLOR_AMBER,
        LeaveNotificationHelper.COLOR_ORANGE,
        "${daysUntilReturn}d"
    )

    val notification = NotificationCompat.Builder(context, LeaveNotificationHelper.CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notif_pulse)
        .setLargeIcon(badgeBitmap)
        .setColor(LeaveNotificationHelper.COLOR_AMBER)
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
        .setGroup(LeaveNotificationHelper.GROUP_KEY_LEAVES)
        .setContentIntent(pendingIntent)
        .addAction(0, openActionLabel, pendingIntent)
        .setAutoCancel(true)
        .build()

    try {
        NotificationManagerCompat.from(context)
            .notify(LeaveNotificationHelper.stableNotificationId(personnel.id, 30000), notification)
    } catch (e: SecurityException) {
        Log.w(LeaveNotificationHelper.TAG, "Missing POST_NOTIFICATIONS permission for approaching return alert", e)
    }
}

internal fun sendPermanenceShiftNotification(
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
    val pendingIntent = LeaveNotificationHelper.buildContentPendingIntent(
        context = context,
        requestCode = LeaveNotificationHelper.stableNotificationId(personnel.id, notifOffset),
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

    val badgeBitmap = LeaveNotificationHelper.createStatusBadgeBitmap(
        LeaveNotificationHelper.COLOR_BLUE,
        LeaveNotificationHelper.COLOR_CYAN,
        if (isToday) "P0" else "P1"
    )
    val channel = if (isToday) LeaveNotificationHelper.CHANNEL_URGENT_ID else LeaveNotificationHelper.CHANNEL_ID

    val notification = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notif_pulse)
        .setLargeIcon(badgeBitmap)
        .setColor(LeaveNotificationHelper.COLOR_BLUE)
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
        .setGroup(LeaveNotificationHelper.GROUP_KEY_LEAVES)
        .setContentIntent(pendingIntent)
        .addAction(0, openActionLabel, pendingIntent)
        .setAutoCancel(true)
        .build()

    try {
        NotificationManagerCompat.from(context)
            .notify(LeaveNotificationHelper.stableNotificationId(personnel.id, notifOffset), notification)
    } catch (e: SecurityException) {
        Log.w(LeaveNotificationHelper.TAG, "Missing POST_NOTIFICATIONS permission for permanence alert", e)
    }
}
