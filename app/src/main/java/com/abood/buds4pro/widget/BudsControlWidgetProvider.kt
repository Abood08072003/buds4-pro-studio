package com.abood.buds4pro.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.abood.buds4pro.BudsApplication
import com.abood.buds4pro.R
import com.abood.buds4pro.data.AudioRouteTarget
import com.abood.buds4pro.service.OfficialAppCoexistence
import com.abood.buds4pro.telemetry.formatDurationShort
import com.abood.buds4pro.ui.MainActivity

/**
 * One UI 7 Home Screen Widget for Buds4 Pro+ Companion.
 * Shows live L/R/Case battery, wear status, estimated remaining time,
 * 1-tap Buds/Phone audio toggle, and 1-tap Official Samsung App shortcut.
 */
class BudsControlWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_TOGGLE_ROUTE = "com.abood.buds4pro.ACTION_WIDGET_TOGGLE_ROUTE"
        const val ACTION_OPEN_OFFICIAL = "com.abood.buds4pro.ACTION_WIDGET_OPEN_OFFICIAL"

        fun requestUpdate(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, BudsControlWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val intent = Intent(context, BudsControlWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val app = runCatching { BudsApplication.instance }.getOrNull() ?: return
        when (intent.action) {
            ACTION_TOGGLE_ROUTE -> {
                val next = app.audioRouter.toggleManualRoute()
                app.smepMonitor.updateCurrentRoute(next)
                updateAll(context)
            }
            ACTION_OPEN_OFFICIAL -> {
                OfficialAppCoexistence.openOfficialBudsApp(context)
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAll(context, appWidgetManager, appWidgetIds)
    }

    private fun updateAll(
        context: Context,
        mgr: AppWidgetManager = AppWidgetManager.getInstance(context),
        ids: IntArray = mgr.getAppWidgetIds(ComponentName(context, BudsControlWidgetProvider::class.java))
    ) {
        val app = runCatching { BudsApplication.instance }.getOrNull()
        val state = app?.smepMonitor?.state?.value
        val usage = app?.smepMonitor?.usageSummary?.value

        for (id in ids) {
            val views = RemoteViews(context.packageName, R.layout.widget_buds_control)

            views.setTextViewText(R.id.widget_title, state?.deviceName ?: "Buds4 Pro+")
            val batLine = if (state?.isConnected == true) {
                val l = if (state.batteryLeft >= 0) "L ${state.batteryLeft}%" else "L --"
                val r = if (state.batteryRight >= 0) "R ${state.batteryRight}%" else "R --"
                val c = if (state.batteryCase >= 0) "  |  Case ${state.batteryCase}%" else ""
                val rem = if (usage != null && usage.estimatedRemainingMillis > 0L) {
                    "  •  ${formatDurationShort(usage.estimatedRemainingMillis, false)} left"
                } else {
                    ""
                }
                "$l · $r$c$rem"
            } else {
                "Disconnected"
            }
            views.setTextViewText(R.id.widget_battery, batLine)

            val isSpeaker = state?.currentRoute == AudioRouteTarget.PHONE_SPEAKER
            views.setTextViewText(
                R.id.widget_btn_route,
                if (isSpeaker) "Phone Speaker" else "Buds Audio"
            )

            val openAppPi = PendingIntent.getActivity(
                context, 10,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppPi)

            val routePi = PendingIntent.getBroadcast(
                context, 11,
                Intent(context, BudsControlWidgetProvider::class.java).apply { action = ACTION_TOGGLE_ROUTE },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widget_btn_route, routePi)

            val officialPi = PendingIntent.getBroadcast(
                context, 12,
                Intent(context, BudsControlWidgetProvider::class.java).apply { action = ACTION_OPEN_OFFICIAL },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widget_btn_official, officialPi)

            mgr.updateAppWidget(id, views)
        }
    }
}
