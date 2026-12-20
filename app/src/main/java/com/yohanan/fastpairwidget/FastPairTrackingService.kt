package com.yohanan.fastpairwidget

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelUuid
import androidx.core.app.NotificationCompat

class FastPairTrackingService : Service() {
    private var scanner: BluetoothLeScanner? = null
    private var scanCallback: ScanCallback? = null
    private val targetAddresses = mutableSetOf<String>()
    private val fastPairUuid = ParcelUuid.fromString("0000fe2c-0000-1000-8000-00805f9b34fb")
    private val mainHandler = Handler(Looper.getMainLooper())
    private var manualScanTimeout: Runnable? = null
    private var waitingForManualResult = false

    private val refreshRunnable = object : Runnable {
        override fun run() {
            if (scanCallback == null) return
            FastPairBatteryWidgetProvider.updateAllWidgets(this@FastPairTrackingService)
            val intervalMs = WidgetSettings.load(this@FastPairTrackingService).refreshIntervalSec * 1000L
            mainHandler.postDelayed(this, intervalMs)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTracking()
                return START_NOT_STICKY
            }
            ACTION_MANUAL_SCAN -> {
                beginManualScanWindow()
                if (scanCallback != null) {
                    // Restart scan cleanly in case BLE got stuck.
                    scanCallback?.let { clearScanRegistration(it) }
                }
                startTracking(fromManualScan = true)
            }
            ACTION_START, null -> startTracking(fromManualScan = false)
        }
        return START_STICKY
    }

    private fun beginManualScanWindow() {
        waitingForManualResult = true
        WidgetSettings.radarState = RadarState.SCANNING
        FastPairBatteryWidgetProvider.updateAllWidgets(this)
        manualScanTimeout?.let { mainHandler.removeCallbacks(it) }
        val timeout = Runnable {
            if (waitingForManualResult) {
                waitingForManualResult = false
                FastPairBatteryWidgetProvider.reportScanResult(this, success = false)
            }
        }
        manualScanTimeout = timeout
        mainHandler.postDelayed(timeout, MANUAL_TIMEOUT_MS)
    }

    private fun finishManualScan(success: Boolean) {
        if (!waitingForManualResult) return
        waitingForManualResult = false
        manualScanTimeout?.let { mainHandler.removeCallbacks(it) }
        manualScanTimeout = null
        FastPairBatteryWidgetProvider.reportScanResult(this, success)
    }

    private fun hasRequiredPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun getBluetoothAdapter(): BluetoothAdapter? {
        return try {
            val bm = getSystemService(BluetoothManager::class.java)
            bm?.adapter
        } catch (_: Exception) {
            null
        }
    }

    private fun startTracking(fromManualScan: Boolean) {
        if (scanCallback != null) return
        createNotificationChannel()
        try {
            startAsForeground(buildNotification(BatteryStore.load(this)))
        } catch (_: Exception) {
            setActiveFlag(false)
            mainHandler.removeCallbacks(refreshRunnable)
            if (fromManualScan) finishManualScan(false)
            stopSelf()
            return
        }

        if (!hasRequiredPermissions()) {
            markUnavailable("חסרה הרשאת Bluetooth / מיקום", fromManualScan)
            return
        }

        val adapter = getBluetoothAdapter()
        if (adapter == null) {
            markUnavailable("במכשיר אין מתאם Bluetooth", fromManualScan)
            return
        }
        val enabled = try {
            adapter.isEnabled
        } catch (_: SecurityException) {
            markUnavailable("אין הרשאה לבדוק את מצב Bluetooth", fromManualScan)
            return
        }
        if (!enabled) {
            markUnavailable("Bluetooth כבוי — הפעל Bluetooth כדי להמשיך", fromManualScan)
            return
        }

        targetAddresses.clear()
        loadTargetAddresses(adapter)

        val activeScanner = try {
            adapter.bluetoothLeScanner
        } catch (_: SecurityException) {
            markUnavailable("אין הרשאה להפעיל סריקת BLE", fromManualScan)
            return
        }
        if (activeScanner == null) {
            markUnavailable("סריקת Bluetooth LE אינה זמינה", fromManualScan)
            return
        }

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (scanCallback !== this) return
                handleResult(result)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                if (scanCallback !== this) return
                results.forEach(::handleResult)
            }

            override fun onScanFailed(errorCode: Int) {
                if (scanCallback !== this) return
                clearScanRegistration(this)
                markUnavailable("סריקת Bluetooth נכשלה (קוד $errorCode)", true)
            }
        }

        scanner = activeScanner
        scanCallback = callback
        try {
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .setReportDelay(0)
                .build()
            activeScanner.startScan(null, settings, callback)
            if (scanCallback !== callback) return
            // Mark active ONLY after startScan() actually succeeded.
            setActiveFlag(true)
            updateNotificationText("הסריקה פעילה — פתח את מכסה הקופסה לקבלת שידור סוללה")
            mainHandler.removeCallbacks(refreshRunnable)
            val intervalMs = WidgetSettings.load(this).refreshIntervalSec * 1000L
            mainHandler.postDelayed(refreshRunnable, intervalMs)
            FastPairBatteryWidgetProvider.updateAllWidgets(this)
        } catch (_: SecurityException) {
            clearScanRegistration(callback)
            markUnavailable("Android חסם את הסריקה — בדוק הרשאות Bluetooth", fromManualScan)
        } catch (e: Exception) {
            clearScanRegistration(callback)
            markUnavailable("לא ניתן להתחיל מעקב Bluetooth: ${e.javaClass.simpleName}", fromManualScan)
        }
    }

    private fun loadTargetAddresses(adapter: BluetoothAdapter) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) return
        val nameRegex = WidgetSettings.getTargetNameRegex(this)
        try {
            adapter.bondedDevices.orEmpty().forEach { device ->
                val name = device.name.orEmpty()
                if (nameRegex.containsMatchIn(name)) {
                    targetAddresses.add(device.address.uppercase())
                }
            }
        } catch (_: SecurityException) {
        }
    }

    private fun handleResult(result: ScanResult) {
        val record = result.scanRecord ?: return
        val data = record.getServiceData(fastPairUuid) ?: return
        val name = try { result.device.name ?: record.deviceName ?: "" }
            catch (_: SecurityException) { record.deviceName ?: "" }
        val address = try { result.device.address.uppercase() } catch (_: Exception) { "" }
        val battery = FastPairBatteryParser.parse(data) ?: return

        val settings = WidgetSettings.load(this)
        val nameRegex = WidgetSettings.getTargetNameRegex(this)
        // Safer matching: match by configured keywords OR paired target address, OR optional "scan any Fast Pair" toggle.
        val matchesTarget = settings.scanAnyFastPair ||
            nameRegex.containsMatchIn(name) ||
            address in targetAddresses
        if (!matchesTarget) return

        val old = BatteryStore.load(this)
        val discoveredName = when {
            name.isNotBlank() && (settings.scanAnyFastPair || nameRegex.containsMatchIn(name)) -> name
            else -> old.deviceName.ifBlank { "soundcore P41i" }
        }
        val updated = old.copy(
            deviceName = discoveredName,
            leftPct = battery.leftPct,
            rightPct = battery.rightPct,
            casePct = battery.casePct,
            leftCharging = battery.leftCharging,
            rightCharging = battery.rightCharging,
            caseCharging = battery.caseCharging
        )
        BatteryStore.save(this, updated)
        if (waitingForManualResult) {
            finishManualScan(true)
        } else if (updated != old) {
            FastPairBatteryWidgetProvider.updateAllWidgets(this)
        }
        updateNotification(updated)
    }

    private fun setActiveFlag(active: Boolean) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean("active", active).apply()
    }

    private fun clearScanRegistration(callback: ScanCallback) {
        try { scanner?.stopScan(callback) } catch (_: Exception) {}
        if (scanCallback === callback) {
            scanCallback = null
            scanner = null
        }
        mainHandler.removeCallbacks(refreshRunnable)
        setActiveFlag(false)
    }

    private fun markUnavailable(message: String, failManualScan: Boolean) {
        mainHandler.removeCallbacks(refreshRunnable)
        setActiveFlag(false)
        updateNotificationText(message)
        if (failManualScan) {
            finishManualScan(false)
        } else {
            FastPairBatteryWidgetProvider.updateAllWidgets(this)
        }
    }

    private fun startAsForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(state: BatteryState): Notification {
        val text = "ימין ${format(state.rightPct)}  •  נרתיק ${format(state.casePct)}  •  שמאל ${format(state.leftPct)}"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_headphones)
            .setContentTitle(state.deviceName.ifBlank { "soundcore P41i" })
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .build()
    }

    private fun updateNotification(state: BatteryState) {
        try {
            getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, buildNotification(state))
        } catch (_: SecurityException) {
        }
    }

    private fun updateNotificationText(text: String) {
        try {
            val state = BatteryStore.load(this)
            val notification = NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_headphones)
                .setContentTitle(state.deviceName.ifBlank { "soundcore P41i" })
                .setContentText(text)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .build()
            getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "מעקב סוללת אוזניות", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun stopTracking() {
        manualScanTimeout?.let { mainHandler.removeCallbacks(it) }
        waitingForManualResult = false
        val callback = scanCallback
        if (callback != null) clearScanRegistration(callback)
        else {
            mainHandler.removeCallbacks(refreshRunnable)
            setActiveFlag(false)
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        manualScanTimeout?.let { mainHandler.removeCallbacks(it) }
        val callback = scanCallback
        if (callback != null) clearScanRegistration(callback)
        else {
            mainHandler.removeCallbacks(refreshRunnable)
            setActiveFlag(false)
        }
        super.onDestroy()
    }

    private fun format(value: Int) = if (value in 0..100) "$value%" else "--%"

    companion object {
        const val ACTION_START = "com.yohanan.fastpairwidget.TRACK_START"
        const val ACTION_STOP = "com.yohanan.fastpairwidget.TRACK_STOP"
        const val ACTION_MANUAL_SCAN = "com.yohanan.fastpairwidget.TRACK_MANUAL_SCAN"
        const val PREFS = "live_tracking"
        private const val CHANNEL_ID = "p41i_live_tracking"
        private const val NOTIFICATION_ID = 4171
        private const val MANUAL_TIMEOUT_MS = 15_000L
    }
}
