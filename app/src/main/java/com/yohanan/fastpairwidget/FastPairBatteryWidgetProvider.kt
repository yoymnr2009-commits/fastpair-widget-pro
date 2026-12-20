package com.yohanan.fastpairwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast

class FastPairBatteryWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        startLiveService(context)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { updateWidget(context, manager, it) }
        startLiveService(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        try {
            context.startService(
                Intent(context, FastPairTrackingService::class.java)
                    .setAction(FastPairTrackingService.ACTION_STOP)
            )
        } catch (_: Exception) {
        }
    }

    private fun startLiveService(context: Context, manualScan: Boolean = false) {
        try {
            val action = if (manualScan) FastPairTrackingService.ACTION_MANUAL_SCAN else FastPairTrackingService.ACTION_START
            val intent = Intent(context, FastPairTrackingService::class.java).setAction(action)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        } catch (_: Exception) {
            if (manualScan) {
                // On Android 12-17 background FGS launch can be restricted; still refresh notifications cleanly.
                val ok = FastPairNotificationListener.refreshFromActiveNotifications()
                reportScanResult(context, ok)
            }
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) {
        super.onAppWidgetOptionsChanged(context, manager, id, newOptions)
        updateWidget(context, manager, id)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_OPEN_DETAILS -> {
                when (WidgetSettings.load(context).clickAction) {
                    WidgetSettings.CLICK_APP -> {
                        val openApp = Intent(context, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        }
                        try { context.startActivity(openApp) } catch (_: Exception) {}
                    }
                    WidgetSettings.CLICK_REFRESH -> triggerManualScan(context)
                    else -> openDeviceDetails(context)
                }
            }
            ACTION_MANUAL_SCAN -> triggerManualScan(context)
            ACTION_RADAR_RESET -> {
                WidgetSettings.radarState = RadarState.IDLE
                updateAllWidgets(context)
            }
        }
    }

    private fun triggerManualScan(context: Context) {
        WidgetSettings.radarState = RadarState.SCANNING
        updateAllWidgets(context)
        FastPairNotificationListener.refreshFromActiveNotifications()
        startLiveService(context, manualScan = true)
    }

    /**
     * Exact verified Preview 2.0 widget click flow (kept 1:1):
     * refresh active GMS notifications -> send captured PendingIntent ->
     * fallback to GMS Fast Pair DevicesList activities -> Toast.
     */
    private fun openDeviceDetails(context: Context) {
        FastPairNotificationListener.refreshFromActiveNotifications()
        val originalGoogleAction = BatteryStore.deviceDetailsIntent
        if (originalGoogleAction != null) {
            try {
                originalGoogleAction.send()
                return
            } catch (_: Exception) {
                BatteryStore.deviceDetailsIntent = null
            }
        }

        if (tryLaunchGoogleActivity(
                context,
                "com.google.android.gms.fastpair.devices.DevicesListSilkActivity"
            )
        ) return

        if (tryLaunchGoogleActivity(
                context,
                "com.google.android.gms.nearby.discovery.devices.DevicesListActivity"
            )
        ) return

        Toast.makeText(
            context,
            "Google לא אפשרה לפתוח את מסכי המכשירים ישירות.",
            Toast.LENGTH_LONG
        ).show()
    }

    private fun tryLaunchGoogleActivity(context: Context, className: String): Boolean {
        return try {
            val intent = Intent().apply {
                component = ComponentName("com.google.android.gms", className)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        const val ACTION_OPEN_DETAILS = "com.yohanan.fastpairwidget.ACTION_OPEN_DETAILS"
        const val ACTION_MANUAL_SCAN = "com.yohanan.fastpairwidget.ACTION_MANUAL_SCAN"
        const val ACTION_RADAR_RESET = "com.yohanan.fastpairwidget.ACTION_RADAR_RESET"
        private val mainHandler = Handler(Looper.getMainLooper())
        private var resetRunnable: Runnable? = null

        fun reportScanResult(context: Context, success: Boolean) {
            val appCtx = context.applicationContext
            WidgetSettings.radarState = if (success) RadarState.SUCCESS else RadarState.ERROR
            updateAllWidgets(appCtx)
            resetRunnable?.let { mainHandler.removeCallbacks(it) }
            val r = Runnable {
                WidgetSettings.radarState = RadarState.IDLE
                updateAllWidgets(appCtx)
            }
            resetRunnable = r
            mainHandler.postDelayed(r, 2500L)
        }

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, FastPairBatteryWidgetProvider::class.java))
            ids.forEach { updateWidget(context, manager, it) }
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, id: Int) {
            val state = BatteryStore.load(context)
            val settings = WidgetSettings.load(context)
            val options = manager.getAppWidgetOptions(id)
            val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 135)

            val layout = if (width < 220 || height < 120) {
                R.layout.widget_fastpair_compact
            } else {
                R.layout.widget_fastpair_battery
            }
            val views = RemoteViews(context.packageName, layout)

            // Render background separately so opacity/color/corners never fade text or rings.
            views.setImageViewBitmap(
                R.id.img_widget_bg,
                RingRenderer.drawWidgetBackground(settings.bgColor, settings.bgOpacity, settings.cornerRadiusDp)
            )
            // Keep root alpha at 1.0 always (fix for the old faded-text bug).
            views.setFloat(R.id.widget_root, "setAlpha", 1f)

            views.setViewVisibility(R.id.tv_device_name, if (settings.showDeviceName) View.VISIBLE else View.INVISIBLE)
            views.setTextViewText(R.id.tv_device_name, state.deviceName)
            views.setTextColor(R.id.tv_device_name, settings.textColor)

            // Glowing radar refresh button in top-left corner.
            views.setImageViewBitmap(R.id.btn_radar_scan, RingRenderer.drawRadarButton(WidgetSettings.radarState))

            val parts = listOf(
                Triple(R.id.img_ring_right, state.rightPct, RingRenderer.Kind.RIGHT_BUD),
                Triple(R.id.img_ring_case, state.casePct, RingRenderer.Kind.CASE),
                Triple(R.id.img_ring_left, state.leftPct, RingRenderer.Kind.LEFT_BUD)
            )
            parts.forEach { (viewId, pct, kind) ->
                val charging = when (kind) {
                    RingRenderer.Kind.RIGHT_BUD -> state.rightCharging
                    RingRenderer.Kind.CASE -> state.caseCharging
                    RingRenderer.Kind.LEFT_BUD -> state.leftCharging
                }
                views.setImageViewBitmap(viewId, RingRenderer.drawRing(pct, charging, kind, settings = settings))
            }

            val pctVis = if (settings.showPercentText) View.VISIBLE else View.GONE
            views.setViewVisibility(R.id.tv_right_pct, pctVis)
            views.setViewVisibility(R.id.tv_case_pct, pctVis)
            views.setViewVisibility(R.id.tv_left_pct, pctVis)
            views.setTextViewText(R.id.tv_right_pct, "ימין: ${formatPct(state.rightPct)}")
            views.setTextViewText(R.id.tv_case_pct, "נרתיק: ${formatPct(state.casePct)}")
            views.setTextViewText(R.id.tv_left_pct, "שמאל: ${formatPct(state.leftPct)}")
            views.setTextColor(R.id.tv_right_pct, settings.textColor)
            views.setTextColor(R.id.tv_case_pct, settings.textColor)
            views.setTextColor(R.id.tv_left_pct, settings.textColor)

            // Main widget click -> ACTION_OPEN_DETAILS (exact Preview 2.0 path)
            val click = Intent(context, FastPairBatteryWidgetProvider::class.java).apply {
                action = ACTION_OPEN_DETAILS
            }
            val pending = PendingIntent.getBroadcast(
                context, 0, click,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)

            // Radar button click -> ACTION_MANUAL_SCAN (separate requestCode 101)
            val scanClick = Intent(context, FastPairBatteryWidgetProvider::class.java).apply {
                action = ACTION_MANUAL_SCAN
            }
            val scanPending = PendingIntent.getBroadcast(
                context, 101, scanClick,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_radar_scan, scanPending)

            manager.updateAppWidget(id, views)
        }

        private fun formatPct(pct: Int) = if (pct in 0..100) "$pct%" else "--%"
    }
}
