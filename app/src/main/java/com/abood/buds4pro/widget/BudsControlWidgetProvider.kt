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
import com.abood.buds4pro.data.BudsAction
import com.abood.buds4pro.protocol.NoiseControlMode
import com.abood.buds4pro.ui.MainActivity

class BudsControlWidgetProvider : AppWidgetProvider() {
    companion object {
        const val ACTION_NOISE_MODE = "com.abood.buds4pro.ACTION_WIDGET_NOISE_MODE"
        const val EXTRA_MODE = "extra_mode"

        fun requestUpdate(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, BudsControlWidgetProvider::class.java))
            if (ids.isEmpty()) return
            for (id in ids) {
                updateSingleWidget(context, mgr, id)
            }
        }

        private fun updateSingleWidget(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val st = BudsApplication.instance.rfcomm.state.value
            val views = RemoteViews(context.packageName, R.layout.widget_buds_control)
            views.setTextViewText(R.id.widget_title, st.deviceName)
            val batText = if (st.batteryLeft >= 0) {
                "L ${st.batteryLeft}%  •  R ${st.batteryRight}%  |  Case ${if (st.batteryCase >= 0) "${st.batteryCase}%" else "—"}"
            } else {
                if (st.isConnected) "Connected" else "Tap to connect"
            }
            views.setTextViewText(R.id.widget_battery, batText)

            val openIntent = PendingIntent.getActivity(
                context, 10, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widget_header_row, openIntent)

            bindModeButton(context, views, R.id.btn_mode_off, NoiseControlMode.OFF, st.noiseControlMode, 101)
            bindModeButton(context, views, R.id.btn_mode_ambient, NoiseControlMode.AMBIENT, st.noiseControlMode, 102)
            bindModeButton(context, views, R.id.btn_mode_adaptive, NoiseControlMode.ADAPTIVE, st.noiseControlMode, 103)
            bindModeButton(context, views, R.id.btn_mode_anc, NoiseControlMode.ANC, st.noiseControlMode, 104)

            mgr.updateAppWidget(widgetId, views)
        }

        private fun bindModeButton(
            context: Context,
            views: RemoteViews,
            viewId: Int,
            mode: NoiseControlMode,
            active: NoiseControlMode,
            reqCode: Int
        ) {
            val intent = Intent(context, BudsControlWidgetProvider::class.java).apply {
                action = ACTION_NOISE_MODE
                putExtra(EXTRA_MODE, mode.name)
            }
            val pi = PendingIntent.getBroadcast(
                context, reqCode, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(viewId, pi)
            views.setInt(
                viewId,
                "setBackgroundColor",
                if (mode == active) 0xFF3E91FF.toInt() else 0xFF28282C.toInt()
            )
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_NOISE_MODE) {
            val modeName = intent.getStringExtra(EXTRA_MODE) ?: return
            val mode = runCatching { NoiseControlMode.valueOf(modeName) }.getOrNull() ?: return
            BudsApplication.instance.actionExecutor.execute(BudsAction.SetNoiseControl(mode))
            requestUpdate(context)
        }
    }
}
