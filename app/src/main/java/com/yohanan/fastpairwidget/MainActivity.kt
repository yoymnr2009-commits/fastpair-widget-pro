package com.yohanan.fastpairwidget

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private var currentTab = TAB_HOME
    private val trackingPrefs by lazy { getSharedPreferences(FastPairTrackingService.PREFS, MODE_PRIVATE) }

    private lateinit var tvHeaderTitle: TextView
    private lateinit var tvHeaderSubtitle: TextView
    private lateinit var previewContainer: View
    private lateinit var tabHome: View
    private lateinit var tabDesign: View
    private lateinit var tabPermissions: View
    private lateinit var tabSettings: View

    private lateinit var previewBg: ImageView
    private lateinit var previewRadar: ImageView
    private lateinit var previewDeviceName: TextView
    private lateinit var previewRingRight: ImageView
    private lateinit var previewRingCase: ImageView
    private lateinit var previewRingLeft: ImageView
    private lateinit var previewTvRight: TextView
    private lateinit var previewTvCase: TextView
    private lateinit var previewTvLeft: TextView

    private lateinit var tvHomeStatus: TextView
    private lateinit var btnToggleTracking: Button
    private lateinit var tvPermSummaryCount: TextView
    private lateinit var tvDesignSummaryOpacity: TextView

    private lateinit var imgGradientBar: ImageView
    private lateinit var tvGradStart: TextView
    private lateinit var tvCritRed: TextView
    private lateinit var seekGradStart: SeekBar
    private lateinit var seekCritRed: SeekBar
    private lateinit var tvTransparencyLabel: TextView
    private lateinit var seekTransparency: SeekBar
    private lateinit var tvRadiusLabel: TextView
    private lateinit var seekRadius: SeekBar
    private lateinit var tvThicknessLabel: TextView
    private lateinit var seekThickness: SeekBar
    private lateinit var btnModeDynamic: Button
    private lateinit var btnModeCustom: Button
    private lateinit var swShowName: SwitchCompat
    private lateinit var swShowPct: SwitchCompat
    private lateinit var swShowBadge: SwitchCompat

    private lateinit var tvPermHealthTitle: TextView
    private lateinit var progressPermissions: ProgressBar
    private lateinit var permissionsList: LinearLayout

    private lateinit var rgClickAction: RadioGroup
    private lateinit var etKeywords: EditText
    private lateinit var swAnyFastPair: SwitchCompat
    private lateinit var tvIntervalLabel: TextView
    private lateinit var btnCheckUpdates: Button
    private lateinit var tvAboutInfo: TextView

    private lateinit var navButtons: Map<Int, Button>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        bindViews()
        setupPresets()
        setupListeners()
        syncUiFromSettings()
        switchTab(TAB_HOME)
    }

    override fun onResume() {
        super.onResume()
        refreshAllDynamicState()
    }

    private fun bindViews() {
        tvHeaderTitle = findViewById(R.id.tv_header_title)
        tvHeaderSubtitle = findViewById(R.id.tv_header_subtitle)
        previewContainer = findViewById(R.id.preview_container)
        tabHome = findViewById(R.id.tab_home)
        tabDesign = findViewById(R.id.tab_design)
        tabPermissions = findViewById(R.id.tab_permissions)
        tabSettings = findViewById(R.id.tab_settings)

        previewBg = findViewById(R.id.preview_widget_bg)
        previewRadar = findViewById(R.id.preview_radar_btn)
        previewDeviceName = findViewById(R.id.preview_device_name)
        previewRingRight = findViewById(R.id.preview_ring_right)
        previewRingCase = findViewById(R.id.preview_ring_case)
        previewRingLeft = findViewById(R.id.preview_ring_left)
        previewTvRight = findViewById(R.id.preview_tv_right)
        previewTvCase = findViewById(R.id.preview_tv_case)
        previewTvLeft = findViewById(R.id.preview_tv_left)

        tvHomeStatus = findViewById(R.id.tv_home_status)
        btnToggleTracking = findViewById(R.id.btn_home_toggle_tracking)
        tvPermSummaryCount = findViewById(R.id.tv_perm_summary_count)
        tvDesignSummaryOpacity = findViewById(R.id.tv_design_summary_opacity)

        imgGradientBar = findViewById(R.id.img_gradient_bar)
        tvGradStart = findViewById(R.id.tv_grad_start)
        tvCritRed = findViewById(R.id.tv_crit_red)
        seekGradStart = findViewById(R.id.seek_grad_start)
        seekCritRed = findViewById(R.id.seek_crit_red)
        tvTransparencyLabel = findViewById(R.id.tv_transparency_label)
        seekTransparency = findViewById(R.id.seek_transparency)
        tvRadiusLabel = findViewById(R.id.tv_radius_label)
        seekRadius = findViewById(R.id.seek_radius)
        tvThicknessLabel = findViewById(R.id.tv_thickness_label)
        seekThickness = findViewById(R.id.seek_thickness)
        btnModeDynamic = findViewById(R.id.btn_mode_dynamic)
        btnModeCustom = findViewById(R.id.btn_mode_custom)
        swShowName = findViewById(R.id.sw_show_name)
        swShowPct = findViewById(R.id.sw_show_pct)
        swShowBadge = findViewById(R.id.sw_show_badge)

        tvPermHealthTitle = findViewById(R.id.tv_perm_health_title)
        progressPermissions = findViewById(R.id.progress_permissions)
        permissionsList = findViewById(R.id.permissions_list)

        rgClickAction = findViewById(R.id.rg_click_action)
        etKeywords = findViewById(R.id.et_keywords)
        swAnyFastPair = findViewById(R.id.sw_any_fastpair)
        tvIntervalLabel = findViewById(R.id.tv_interval_label)
        btnCheckUpdates = findViewById(R.id.btn_check_updates)
        tvAboutInfo = findViewById(R.id.tv_about_info)

        navButtons = mapOf(
            TAB_HOME to findViewById(R.id.nav_home),
            TAB_DESIGN to findViewById(R.id.nav_design),
            TAB_PERMISSIONS to findViewById(R.id.nav_permissions),
            TAB_SETTINGS to findViewById(R.id.nav_settings)
        )

        val pkgInfo = try { packageManager.getPackageInfo(packageName, 0) } catch (_: Exception) { null }
        val ver = pkgInfo?.versionName ?: "1.0.0"
        tvAboutInfo.text = "Fast Pair סוללה Pro • גרסה $ver\n$packageName"
    }

    private fun setupPresets() {
        val row = findViewById<LinearLayout>(R.id.presets_row)
        row.removeAllViews()
        val presets = listOf(
            Preset("Pixel כהה", "#1B2028", "#F1F5F9", "#38BDF8", true, 88),
            Preset("כחול זכוכית", "#0F2744", "#E0F2FE", "#38BDF8", false, 65),
            Preset("יער", "#10241D", "#ECFDF5", "#34D399", false, 82),
            Preset("שקוף", "#000000", "#FFFFFF", "#A78BFA", true, 40),
            Preset("בהיר", "#F1F5F9", "#0F172A", "#0284C7", true, 92)
        )
        presets.forEach { p ->
            val btn = Button(this).apply {
                text = p.label
                textSize = 10f
                isAllCaps = false
                setTextColor(Color.parseColor("#E2E8F0"))
                setBackgroundResource(R.drawable.btn_secondary_bg)
                setPadding(12, 6, 12, 6)
                val lp = LinearLayout.LayoutParams(0, dp(36), 1f)
                lp.setMargins(4, 0, 4, 0)
                layoutParams = lp
                setOnClickListener {
                    val cur = WidgetSettings.load(this@MainActivity)
                    WidgetSettings.save(
                        this@MainActivity,
                        cur.copy(
                            bgColor = Color.parseColor(p.bg),
                            textColor = Color.parseColor(p.text),
                            customAccentColor = Color.parseColor(p.accent),
                            dynamicColorMode = p.dynamic,
                            bgOpacity = p.opacity
                        )
                    )
                    applyAndRefresh("הוחלה ערכה: ${p.label}")
                }
            }
            row.addView(btn)
        }
    }

    private fun setupListeners() {
        navButtons.forEach { (tab, btn) ->
            btn.setOnClickListener { switchTab(tab) }
        }
        findViewById<Button>(R.id.btn_header_refresh).setOnClickListener {
            FastPairNotificationListener.refreshFromActiveNotifications()
            FastPairBatteryWidgetProvider.updateAllWidgets(this)
            refreshAllDynamicState()
            Toast.makeText(this, "הווידג'ט רוענן", Toast.LENGTH_SHORT).show()
        }
        findViewById<LinearLayout>(R.id.card_go_permissions).setOnClickListener { switchTab(TAB_PERMISSIONS) }
        findViewById<LinearLayout>(R.id.card_go_design).setOnClickListener { switchTab(TAB_DESIGN) }

        findViewById<FrameLayout>(R.id.preview_widget_card).setOnClickListener {
            sendBroadcast(Intent(this, FastPairBatteryWidgetProvider::class.java).setAction(FastPairBatteryWidgetProvider.ACTION_OPEN_DETAILS))
        }
        previewRadar.setOnClickListener { triggerManualScanFromApp() }
        findViewById<Button>(R.id.btn_home_manual_scan).setOnClickListener { triggerManualScanFromApp() }
        btnToggleTracking.setOnClickListener {
            if (trackingPrefs.getBoolean("active", false)) stopLiveTracking() else requestPermissionsAndStartTracking()
        }

        btnModeDynamic.setOnClickListener {
            val s = WidgetSettings.load(this)
            WidgetSettings.save(this, s.copy(dynamicColorMode = true))
            applyAndRefresh()
        }
        btnModeCustom.setOnClickListener {
            val s = WidgetSettings.load(this)
            WidgetSettings.save(this, s.copy(dynamicColorMode = false))
            applyAndRefresh()
        }
        findViewById<Button>(R.id.btn_pick_bg).setOnClickListener {
            showColorPicker("בחר צבע רקע", WidgetSettings.load(this).bgColor) { color ->
                WidgetSettings.save(this, WidgetSettings.load(this).copy(bgColor = color))
                applyAndRefresh()
            }
        }
        findViewById<Button>(R.id.btn_pick_text).setOnClickListener {
            showColorPicker("בחר צבע טקסט", WidgetSettings.load(this).textColor) { color ->
                WidgetSettings.save(this, WidgetSettings.load(this).copy(textColor = color))
                applyAndRefresh()
            }
        }
        findViewById<Button>(R.id.btn_pick_accent).setOnClickListener {
            showColorPicker("בחר צבע טבעות קבוע", WidgetSettings.load(this).customAccentColor) { color ->
                WidgetSettings.save(this, WidgetSettings.load(this).copy(customAccentColor = color, dynamicColorMode = false))
                applyAndRefresh()
            }
        }

        val seekListener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser || bar == null) return
                val cur = WidgetSettings.load(this@MainActivity)
                val updated = when (bar.id) {
                    R.id.seek_grad_start -> {
                        val gs = (progress + 15).coerceIn(15, 100)
                        val cr = cur.criticalRedPct.coerceAtMost((gs - 5).coerceAtLeast(0))
                        seekCritRed.progress = cr
                        cur.copy(dynamicColorMode = true, gradientStartPct = gs, criticalRedPct = cr)
                    }
                    R.id.seek_crit_red -> {
                        val cr = progress.coerceIn(0, 50)
                        val gs = cur.gradientStartPct.coerceAtLeast((cr + 5).coerceAtMost(100))
                        seekGradStart.progress = (gs - 15).coerceIn(0, 85)
                        cur.copy(dynamicColorMode = true, gradientStartPct = gs, criticalRedPct = cr)
                    }
                    R.id.seek_transparency -> cur.copy(bgOpacity = (progress + 20).coerceIn(20, 100))
                    R.id.seek_radius -> cur.copy(cornerRadiusDp = (progress + 12).coerceIn(12, 32))
                    R.id.seek_thickness -> cur.copy(ringThickness = progress.coerceIn(0, 2))
                    else -> cur
                }
                WidgetSettings.save(this@MainActivity, updated)
                updatePreviewAndLabels(updated)
                FastPairBatteryWidgetProvider.updateAllWidgets(this@MainActivity)
            }
            override fun onStartTrackingTouch(bar: SeekBar?) {}
            override fun onStopTrackingTouch(bar: SeekBar?) {}
        }
        listOf(seekGradStart, seekCritRed, seekTransparency, seekRadius, seekThickness).forEach {
            it.setOnSeekBarChangeListener(seekListener)
        }

        swShowName.setOnCheckedChangeListener { _, checked ->
            WidgetSettings.save(this, WidgetSettings.load(this).copy(showDeviceName = checked))
            applyAndRefresh()
        }
        swShowPct.setOnCheckedChangeListener { _, checked ->
            WidgetSettings.save(this, WidgetSettings.load(this).copy(showPercentText = checked))
            applyAndRefresh()
        }
        swShowBadge.setOnCheckedChangeListener { _, checked ->
            WidgetSettings.save(this, WidgetSettings.load(this).copy(showChargingBadge = checked))
            applyAndRefresh()
        }

        rgClickAction.setOnCheckedChangeListener { _, checkedId ->
            val mode = when (checkedId) {
                R.id.rb_click_app -> WidgetSettings.CLICK_APP
                R.id.rb_click_refresh -> WidgetSettings.CLICK_REFRESH
                else -> WidgetSettings.CLICK_FASTPAIR
            }
            WidgetSettings.save(this, WidgetSettings.load(this).copy(clickAction = mode))
        }

        findViewById<Button>(R.id.btn_save_keywords).setOnClickListener {
            val csv = etKeywords.text.toString().trim().ifBlank { WidgetSettings.DEFAULT_KEYWORDS }
            WidgetSettings.save(this, WidgetSettings.load(this).copy(keywordsCsv = csv))
            Toast.makeText(this, "מילות המפתח נשמרו", Toast.LENGTH_SHORT).show()
        }

        swAnyFastPair.setOnCheckedChangeListener { _, checked ->
            WidgetSettings.save(this, WidgetSettings.load(this).copy(scanAnyFastPair = checked))
        }

        findViewById<Button>(R.id.btn_int_15).setOnClickListener { setInterval(15) }
        findViewById<Button>(R.id.btn_int_30).setOnClickListener { setInterval(30) }
        findViewById<Button>(R.id.btn_int_60).setOnClickListener { setInterval(60) }

        btnCheckUpdates.setOnClickListener { checkForUpdates() }

        findViewById<Button>(R.id.btn_reset_settings).setOnClickListener {
            WidgetSettings.reset(this)
            syncUiFromSettings()
            FastPairBatteryWidgetProvider.updateAllWidgets(this)
            Toast.makeText(this, "כל ההגדרות אופסו לברירת מחדל", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setInterval(sec: Int) {
        WidgetSettings.save(this, WidgetSettings.load(this).copy(refreshIntervalSec = sec))
        tvIntervalLabel.text = "תדירות רענון ווידג'ט: $sec שניות"
        Toast.makeText(this, "תדירות עודכנה ל-$sec שניות", Toast.LENGTH_SHORT).show()
    }

    private fun showColorPicker(title: String, current: Int, onPick: (Int) -> Unit) {
        val swatches = listOf(
            Color.parseColor("#1B2028"),
            Color.parseColor("#0F172A"),
            Color.parseColor("#0F2744"),
            Color.parseColor("#10241D"),
            Color.parseColor("#2A1525"),
            Color.parseColor("#000000"),
            Color.parseColor("#F1F5F9"),
            Color.parseColor("#38BDF8"),
            Color.parseColor("#00E676"),
            Color.parseColor("#FBBF24"),
            Color.parseColor("#FB7185"),
            Color.parseColor("#A78BFA")
        )
        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 24, 40, 8)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(grid)
            .setNegativeButton("סגור", null)
            .create()

        swatches.chunked(4).forEach { rowColors ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 10, 0, 10) }
            }
            rowColors.forEach { c ->
                val v = View(this).apply {
                    val lp = LinearLayout.LayoutParams(dp(46), dp(46)).apply { setMargins(12, 0, 12, 0) }
                    layoutParams = lp
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(c)
                        setStroke(if (c == current) 6 else 2, if (c == current) Color.parseColor("#38BDF8") else Color.parseColor("#55FFFFFF"))
                    }
                    setOnClickListener {
                        onPick(c)
                        dialog.dismiss()
                    }
                }
                row.addView(v)
            }
            grid.addView(row)
        }
        dialog.show()
    }

    private fun switchTab(tab: Int) {
        currentTab = tab
        tabHome.visibility = if (tab == TAB_HOME) View.VISIBLE else View.GONE
        tabDesign.visibility = if (tab == TAB_DESIGN) View.VISIBLE else View.GONE
        tabPermissions.visibility = if (tab == TAB_PERMISSIONS) View.VISIBLE else View.GONE
        tabSettings.visibility = if (tab == TAB_SETTINGS) View.VISIBLE else View.GONE
        previewContainer.visibility = if (tab == TAB_HOME || tab == TAB_DESIGN) View.VISIBLE else View.GONE

        tvHeaderTitle.text = when (tab) {
            TAB_DESIGN -> "עיצוב והתאמה אישית"
            TAB_PERMISSIONS -> "הרשאות מערכת"
            TAB_SETTINGS -> "הגדרות אפליקציה"
            else -> "Fast Pair סוללה Pro"
        }

        navButtons.forEach { (id, btn) ->
            val active = id == tab
            btn.setTextColor(ContextCompat.getColor(this, if (active) R.color.accent_sky else R.color.text_secondary))
        }
        refreshAllDynamicState()
    }

    private fun syncUiFromSettings() {
        val s = WidgetSettings.load(this)
        seekGradStart.progress = (s.gradientStartPct - 15).coerceIn(0, 85)
        seekCritRed.progress = s.criticalRedPct.coerceIn(0, 50)
        seekTransparency.progress = (s.bgOpacity - 20).coerceIn(0, 80)
        seekRadius.progress = (s.cornerRadiusDp - 12).coerceIn(0, 20)
        seekThickness.progress = s.ringThickness.coerceIn(0, 2)
        swShowName.isChecked = s.showDeviceName
        swShowPct.isChecked = s.showPercentText
        swShowBadge.isChecked = s.showChargingBadge
        etKeywords.setText(s.keywordsCsv)
        swAnyFastPair.isChecked = s.scanAnyFastPair
        tvIntervalLabel.text = "תדירות רענון ווידג'ט: ${s.refreshIntervalSec} שניות"
        when (s.clickAction) {
            WidgetSettings.CLICK_APP -> rgClickAction.check(R.id.rb_click_app)
            WidgetSettings.CLICK_REFRESH -> rgClickAction.check(R.id.rb_click_refresh)
            else -> rgClickAction.check(R.id.rb_click_fastpair)
        }
        updatePreviewAndLabels(s)
    }

    private fun applyAndRefresh(toast: String? = null) {
        val s = WidgetSettings.load(this)
        updatePreviewAndLabels(s)
        FastPairBatteryWidgetProvider.updateAllWidgets(this)
        if (toast != null) Toast.makeText(this, toast, Toast.LENGTH_SHORT).show()
    }

    private fun updatePreviewAndLabels(s: WidgetAppearance) {
        tvGradStart.text = "תחילת המעבר ההדרגתי (מירוק): ${s.gradientStartPct}%"
        tvCritRed.text = "תחילת האדום האחרון (קריטי): ${s.criticalRedPct}%"
        tvTransparencyLabel.text = "שקיפות רקע בלבד: ${s.bgOpacity}%"
        tvRadiusLabel.text = "עיגול פינות: ${s.cornerRadiusDp}dp"
        tvThicknessLabel.text = "עובי טבעות: " + when (s.ringThickness) { 0 -> "דק"; 2 -> "עבה"; else -> "בינוני" }
        tvDesignSummaryOpacity.text = "${s.bgOpacity}%"

        btnModeDynamic.setBackgroundResource(if (s.dynamicColorMode) R.drawable.btn_primary_bg else R.drawable.btn_secondary_bg)
        btnModeDynamic.setTextColor(if (s.dynamicColorMode) Color.parseColor("#0B1018") else Color.parseColor("#F1F5F9"))
        btnModeCustom.setBackgroundResource(if (!s.dynamicColorMode) R.drawable.btn_primary_bg else R.drawable.btn_secondary_bg)
        btnModeCustom.setTextColor(if (!s.dynamicColorMode) Color.parseColor("#0B1018") else Color.parseColor("#F1F5F9"))

        imgGradientBar.setImageBitmap(RingRenderer.drawGradientBar(s))

        val state = BatteryStore.load(this)
        val previewState = if (state.rightPct in 0..100 || state.casePct in 0..100 || state.leftPct in 0..100) {
            state
        } else {
            BatteryState(state.deviceName, 86, 62, 34, false, true, false)
        }
        previewBg.setImageBitmap(RingRenderer.drawWidgetBackground(s.bgColor, s.bgOpacity, s.cornerRadiusDp))
        previewRadar.setImageBitmap(RingRenderer.drawRadarButton(WidgetSettings.radarState))
        previewDeviceName.visibility = if (s.showDeviceName) View.VISIBLE else View.INVISIBLE
        previewDeviceName.text = previewState.deviceName
        previewDeviceName.setTextColor(s.textColor)

        previewRingRight.setImageBitmap(RingRenderer.drawRing(previewState.rightPct, previewState.rightCharging, RingRenderer.Kind.RIGHT_BUD, settings = s))
        previewRingCase.setImageBitmap(RingRenderer.drawRing(previewState.casePct, previewState.caseCharging, RingRenderer.Kind.CASE, settings = s))
        previewRingLeft.setImageBitmap(RingRenderer.drawRing(previewState.leftPct, previewState.leftCharging, RingRenderer.Kind.LEFT_BUD, settings = s))

        val vis = if (s.showPercentText) View.VISIBLE else View.GONE
        previewTvRight.visibility = vis
        previewTvCase.visibility = vis
        previewTvLeft.visibility = vis
        previewTvRight.text = "ימין: ${format(previewState.rightPct)}"
        previewTvCase.text = "נרתיק: ${format(previewState.casePct)}"
        previewTvLeft.text = "שמאל: ${format(previewState.leftPct)}"
        previewTvRight.setTextColor(s.textColor)
        previewTvCase.setTextColor(s.textColor)
        previewTvLeft.setTextColor(s.textColor)
    }

    private fun refreshAllDynamicState() {
        val active = trackingPrefs.getBoolean("active", false)
        val state = BatteryStore.load(this)
        tvHeaderSubtitle.text = if (active) "מעקב חי פעיל" else "מעקב מושהה"
        tvHeaderSubtitle.setTextColor(ContextCompat.getColor(this, if (active) R.color.accent_green else R.color.text_secondary))
        btnToggleTracking.text = if (active) "עצירת המעקב החי" else "הפעלת מעקב סוללה חי"
        tvHomeStatus.text = "ימין: ${format(state.rightPct)}  •  נרתיק: ${format(state.casePct)}  •  שמאל: ${format(state.leftPct)}\n" +
            if (active) "השירות מאזין לשידורי Fast Pair. פתח את מכסה הקופסה לרענון מיידי." else "המעקב החי כבוי כרגע."

        val s = WidgetSettings.load(this)
        updatePreviewAndLabels(s)
        renderPermissionsList()
    }

    private fun renderPermissionsList() {
        val notifListenerOk = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
        val btOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else true
        val locOk = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val postNotifOk = Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val pm = getSystemService(PowerManager::class.java)
        val batteryOk = pm?.isIgnoringBatteryOptimizations(packageName) == true

        val items = listOf(
            PermItem("גישה להתראות (Fast Pair)", "חיוני ללחיצת הווידג'ט ולפתיחת פרטי האוזניות", notifListenerOk) {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            },
            PermItem("מכשירים קרובים (Bluetooth)", "סריקת שידורי סוללה באנדרואיד 12+", btOk) {
                requestPermissionsAndStartTracking()
            },
            PermItem("מיקום מדויק", "מסייע למנוע סינון של שידורי BLE", locOk) {
                requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), REQUEST_PERMS)
            },
            PermItem("הצגת התראות", "התראת מעקב פעיל ברקע (אנדרואיד 13+)", postNotifOk) {
                if (Build.VERSION.SDK_INT >= 33) {
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_PERMS)
                }
            },
            PermItem("החרגה מחיסכון בסוללה", "מונע סגירת השירות כשהמסך כבוי", batteryOk) {
                try {
                    startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                            .setData(Uri.parse("package:$packageName"))
                    )
                } catch (_: Exception) {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                }
            }
        )

        val granted = items.count { it.granted }
        tvPermSummaryCount.text = "$granted/${items.size}"
        tvPermSummaryCount.setTextColor(ContextCompat.getColor(this, if (granted == items.size) R.color.accent_green else R.color.accent_amber))
        tvPermHealthTitle.text = "בריאות הרשאות: $granted/${items.size}"
        progressPermissions.max = items.size
        progressPermissions.progress = granted

        permissionsList.removeAllViews()
        items.forEach { item ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.card_bg)
                setPadding(36, 30, 36, 30)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(0, 0, 0, 20) }
            }
            val title = TextView(this).apply {
                text = (if (item.granted) "✓ " else "⚠ ") + item.title
                textSize = 14f
                setTextColor(ContextCompat.getColor(this@MainActivity, if (item.granted) R.color.accent_green else R.color.accent_amber))
            }
            val desc = TextView(this).apply {
                text = item.desc
                textSize = 12f
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_secondary))
                setPadding(0, 6, 0, 14)
            }
            val btn = Button(this).apply {
                text = if (item.granted) "פעיל (ניהול)" else "הפעל הרשאה"
                textSize = 12f
                isAllCaps = false
                setBackgroundResource(if (item.granted) R.drawable.btn_secondary_bg else R.drawable.btn_primary_bg)
                setTextColor(if (item.granted) Color.parseColor("#E2E8F0") else Color.parseColor("#0B1018"))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(38))
                setOnClickListener {
                    try { item.action() } catch (_: Exception) {
                        Toast.makeText(this@MainActivity, "לא ניתן לפתוח מסך זה במכשיר", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            card.addView(title)
            card.addView(desc)
            card.addView(btn)
            permissionsList.addView(card)
        }
    }

    private fun triggerManualScanFromApp() {
        WidgetSettings.radarState = RadarState.SCANNING
        updatePreviewAndLabels(WidgetSettings.load(this))
        sendBroadcast(Intent(this, FastPairBatteryWidgetProvider::class.java).setAction(FastPairBatteryWidgetProvider.ACTION_MANUAL_SCAN))
        Toast.makeText(this, "מתחיל סריקת ראדר ידנית...", Toast.LENGTH_SHORT).show()
    }

    private fun requestPermissionsAndStartTracking() {
        val required = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            required.add(Manifest.permission.BLUETOOTH_SCAN)
            required.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        required.add(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) {
            required.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = required.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), REQUEST_PERMS)
            return
        }
        startLiveTracking()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_PERMS) {
            val scanOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                    checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
            } else {
                checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            }
            if (scanOk) startLiveTracking()
            else Toast.makeText(this, "חסרות הרשאות Bluetooth / מיקום לסריקה", Toast.LENGTH_LONG).show()
            refreshAllDynamicState()
        }
    }

    private fun startLiveTracking() {
        try {
            val intent = Intent(this, FastPairTrackingService::class.java).setAction(FastPairTrackingService.ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
            Toast.makeText(this, "מפעיל מעקב חי ברקע...", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "לא ניתן להפעיל שירות: ${e.javaClass.simpleName}", Toast.LENGTH_LONG).show()
        }
        refreshAllDynamicState()
    }

    private fun stopLiveTracking() {
        try {
            startService(Intent(this, FastPairTrackingService::class.java).setAction(FastPairTrackingService.ACTION_STOP))
        } catch (_: Exception) {
        }
        refreshAllDynamicState()
    }

    private fun checkForUpdates() {
        btnCheckUpdates.isEnabled = false
        btnCheckUpdates.text = "בודק עדכונים..."
        AppUpdater.check(this) { result ->
            btnCheckUpdates.isEnabled = true
            btnCheckUpdates.text = "בדיקת עדכונים מ-GitHub"
            result.fold(
                onSuccess = { update ->
                    if (update == null) {
                        Toast.makeText(this, "האפליקציה מעודכנת לגרסה האחרונה", Toast.LENGTH_SHORT).show()
                    } else {
                        val notes = update.notes.replace(Regex("(?m)^versionCode:.*$"), "").trim()
                        AlertDialog.Builder(this)
                            .setTitle("נמצא עדכון ${update.versionName}")
                            .setMessage(if (notes.isBlank()) "גרסה חדשה זמינה להתקנה." else notes)
                            .setNegativeButton("אחר כך", null)
                            .setPositiveButton("הורדה והתקנה") { _, _ ->
                                AppUpdater.downloadAndInstall(this, update) { dl ->
                                    dl.fold(
                                        onSuccess = { Toast.makeText(this, it, Toast.LENGTH_SHORT).show() },
                                        onFailure = { Toast.makeText(this, it.message ?: "ההתקנה נכשלה", Toast.LENGTH_LONG).show() }
                                    )
                                }
                            }
                            .show()
                    }
                },
                onFailure = {
                    Toast.makeText(this, it.message ?: "שגיאה בבדיקת עדכונים", Toast.LENGTH_LONG).show()
                }
            )
        }
    }

    private fun format(value: Int) = if (value in 0..100) "$value%" else "--%"
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private data class Preset(val label: String, val bg: String, val text: String, val accent: String, val dynamic: Boolean, val opacity: Int)
    private data class PermItem(val title: String, val desc: String, val granted: Boolean, val action: () -> Unit)

    companion object {
        private const val TAB_HOME = 0
        private const val TAB_DESIGN = 1
        private const val TAB_PERMISSIONS = 2
        private const val TAB_SETTINGS = 3
        private const val REQUEST_PERMS = 5101
    }
}
