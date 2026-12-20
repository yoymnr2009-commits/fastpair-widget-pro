package com.yohanan.fastpairwidget

import android.content.Context
import android.graphics.Color
import java.util.Locale

data class WidgetAppearance(
    val bgColor: Int = Color.parseColor("#1B2028"),
    val textColor: Int = Color.parseColor("#F1F5F9"),
    val customAccentColor: Int = Color.parseColor("#38BDF8"),
    val dynamicColorMode: Boolean = true,
    val gradientStartPct: Int = 50,
    val criticalRedPct: Int = 5,
    val bgOpacity: Int = 85,
    val cornerRadiusDp: Int = 24,
    val ringThickness: Int = 1,
    val showDeviceName: Boolean = true,
    val showPercentText: Boolean = true,
    val showChargingBadge: Boolean = true,
    val clickAction: String = WidgetSettings.CLICK_FASTPAIR,
    val scanAnyFastPair: Boolean = false,
    val refreshIntervalSec: Int = 20,
    val keywordsCsv: String = WidgetSettings.DEFAULT_KEYWORDS
)

enum class RadarState { IDLE, SCANNING, SUCCESS, ERROR }

object WidgetSettings {
    private const val PREFS = "widget_appearance"
    const val CLICK_FASTPAIR = "fastpair_details"
    const val CLICK_APP = "open_app"
    const val CLICK_REFRESH = "refresh_only"
    const val DEFAULT_KEYWORDS = "soundcore, p41i, a3937, fast pair, fastpair"

    @Volatile
    var radarState: RadarState = RadarState.IDLE

    fun load(context: Context): WidgetAppearance {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val gradStart = p.getInt("gradient_start_pct", 50).coerceIn(15, 100)
        val critRed = p.getInt("critical_red_pct", 5).coerceIn(0, (gradStart - 5).coerceAtLeast(0))
        return WidgetAppearance(
            bgColor = p.getInt("bg_color", Color.parseColor("#1B2028")),
            textColor = p.getInt("text_color", Color.parseColor("#F1F5F9")),
            customAccentColor = p.getInt("custom_accent_color", Color.parseColor("#38BDF8")),
            dynamicColorMode = p.getBoolean("dynamic_color_mode", true),
            gradientStartPct = gradStart,
            criticalRedPct = critRed,
            bgOpacity = p.getInt("transparency", 85).coerceIn(20, 100),
            cornerRadiusDp = p.getInt("corner_radius_dp", 24).coerceIn(12, 32),
            ringThickness = p.getInt("ring_thickness", 1).coerceIn(0, 2),
            showDeviceName = p.getBoolean("show_device_name", true),
            showPercentText = p.getBoolean("show_percent_text", true),
            showChargingBadge = p.getBoolean("show_charging_badge", true),
            clickAction = p.getString("click_action", CLICK_FASTPAIR) ?: CLICK_FASTPAIR,
            scanAnyFastPair = p.getBoolean("scan_any_fastpair", false),
            refreshIntervalSec = p.getInt("refresh_interval_sec", 20).coerceIn(15, 120),
            keywordsCsv = p.getString("keywords_csv", DEFAULT_KEYWORDS) ?: DEFAULT_KEYWORDS
        )
    }

    fun save(context: Context, s: WidgetAppearance) {
        val gradStart = s.gradientStartPct.coerceIn(15, 100)
        val critRed = s.criticalRedPct.coerceIn(0, (gradStart - 5).coerceAtLeast(0))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("bg_color", s.bgColor)
            .putInt("text_color", s.textColor)
            .putInt("custom_accent_color", s.customAccentColor)
            .putBoolean("dynamic_color_mode", s.dynamicColorMode)
            .putInt("gradient_start_pct", gradStart)
            .putInt("critical_red_pct", critRed)
            .putInt("transparency", s.bgOpacity.coerceIn(20, 100))
            .putInt("corner_radius_dp", s.cornerRadiusDp.coerceIn(12, 32))
            .putInt("ring_thickness", s.ringThickness.coerceIn(0, 2))
            .putBoolean("show_device_name", s.showDeviceName)
            .putBoolean("show_percent_text", s.showPercentText)
            .putBoolean("show_charging_badge", s.showChargingBadge)
            .putString("click_action", s.clickAction)
            .putBoolean("scan_any_fastpair", s.scanAnyFastPair)
            .putInt("refresh_interval_sec", s.refreshIntervalSec.coerceIn(15, 120))
            .putString("keywords_csv", s.keywordsCsv)
            .apply()
    }

    fun reset(context: Context) {
        save(context, WidgetAppearance())
    }

    fun getKeywords(context: Context): List<String> {
        val raw = load(context).keywordsCsv
        val parsed = raw.split(",")
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .distinct()
        return if (parsed.isEmpty()) listOf("soundcore", "p41i", "a3937", "fast pair", "fastpair") else parsed
    }

    fun getTargetNameRegex(context: Context): Regex {
        val keywords = getKeywords(context)
            .filter { it != "fast pair" && it != "fastpair" }
        val source = if (keywords.isEmpty()) listOf("soundcore", "p41i", "a3937") else keywords
        return Regex(source.joinToString("|") { Regex.escape(it) }, RegexOption.IGNORE_CASE)
    }
}
