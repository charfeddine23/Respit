package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RespiteWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        widgetScope.launch {
            try {
                val snapshot = RespiteWidgetDataLoader.load(appContext)
                appWidgetIds.forEach { widgetId ->
                    val views = buildRemoteViews(appContext, snapshot)
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } catch (error: Exception) {
                Log.w(TAG, "Failed to update Respite home screen widget", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_WIDGET) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, RespiteWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                onUpdate(appContext, manager, ids)
            }
        }
    }

    private fun buildRemoteViews(
        context: Context,
        snapshot: RespiteWidgetSnapshot
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_respite_dashboard)
        val layoutDir = if (snapshot.isRtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        views.setInt(R.id.widget_root, "setLayoutDirection", layoutDir)

        views.setTextViewText(R.id.widget_title, snapshot.title)
        views.setTextViewText(R.id.widget_date, snapshot.dateLabel)
        views.setTextViewText(R.id.widget_today_label, snapshot.todayLabel)
        views.setTextViewText(R.id.widget_today_name, snapshot.todayName)
        views.setTextViewText(R.id.widget_today_rank, snapshot.todayRank)
        views.setViewVisibility(
            R.id.widget_today_rank,
            if (snapshot.todayRank.isNotBlank()) View.VISIBLE else View.GONE
        )

        views.setTextViewText(R.id.widget_tomorrow_label, snapshot.tomorrowLabel)
        views.setTextViewText(R.id.widget_tomorrow_name, snapshot.tomorrowName)
        views.setTextViewText(R.id.widget_tomorrow_rank, snapshot.tomorrowRank)
        views.setViewVisibility(
            R.id.widget_tomorrow_rank,
            if (snapshot.tomorrowRank.isNotBlank()) View.VISIBLE else View.GONE
        )

        views.setTextViewText(R.id.widget_next_duty_text, snapshot.nextDutyLine)
        views.setTextViewText(R.id.widget_on_leave_badge, snapshot.onLeaveBadge)
        views.setTextColor(
            R.id.widget_on_leave_badge,
            if (snapshot.hasOverdue) Color.parseColor("#FFFCA5A5") else Color.parseColor("#FFFDE68A")
        )

        // Open main app (Home)
        val openHomeIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openHomePi = PendingIntent.getActivity(
            context,
            REQ_OPEN_HOME,
            openHomeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_title, openHomePi)
        views.setOnClickPendingIntent(R.id.widget_on_leave_badge, openHomePi)

        // Open Permanence schedule when tapping duty tiles or next duty footer
        val openDutyIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_permanence", true)
        }
        val openDutyPi = PendingIntent.getActivity(
            context,
            REQ_OPEN_DUTY,
            openDutyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_today_tile, openDutyPi)
        views.setOnClickPendingIntent(R.id.widget_tomorrow_tile, openDutyPi)
        views.setOnClickPendingIntent(R.id.widget_footer, openDutyPi)

        // Explicit manual refresh action
        val refreshIntent = Intent(context, RespiteWidgetProvider::class.java).apply {
            action = ACTION_REFRESH_WIDGET
        }
        val refreshPi = PendingIntent.getBroadcast(
            context,
            REQ_REFRESH,
            refreshIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPi)

        return views
    }

    companion object {
        private const val TAG = "RespiteWidgetProvider"
        const val ACTION_REFRESH_WIDGET = "com.example.widget.ACTION_REFRESH_WIDGET"
        private const val REQ_OPEN_HOME = 9301
        private const val REQ_OPEN_DUTY = 9302
        private const val REQ_REFRESH = 9303
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun requestRefresh(context: Context) {
            runCatching {
                val appContext = context.applicationContext
                val manager = AppWidgetManager.getInstance(appContext)
                val component = ComponentName(appContext, RespiteWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isEmpty()) return
                val intent = Intent(appContext, RespiteWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                appContext.sendBroadcast(intent)
            }.onFailure { error ->
                Log.w(TAG, "Unable to request widget refresh", error)
            }
        }
    }
}
