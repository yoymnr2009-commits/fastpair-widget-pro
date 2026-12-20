package com.yohanan.fastpairwidget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader

object RingRenderer {

    enum class Kind { RIGHT_BUD, CASE, LEFT_BUD }

    fun drawWidgetBackground(
        bgColor: Int,
        opacityPercent: Int,
        cornerRadiusDp: Int,
        widthPx: Int = 640,
        heightPx: Int = 320
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val alpha = ((opacityPercent.coerceIn(20, 100) / 100f) * 255f).toInt().coerceIn(0, 255)
        val colorWithAlpha = Color.argb(alpha, Color.red(bgColor), Color.green(bgColor), Color.blue(bgColor))
        val radiusPx = (cornerRadiusDp.coerceIn(12, 32) * 2.4f)

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = colorWithAlpha
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = Color.argb(38, 255, 255, 255)
        }
        val rect = RectF(1.5f, 1.5f, widthPx - 1.5f, heightPx - 1.5f)
        canvas.drawRoundRect(rect, radiusPx, radiusPx, fill)
        canvas.drawRoundRect(rect, radiusPx, radiusPx, stroke)
        return bitmap
    }

    fun drawRadarButton(state: RadarState, sizePx: Int = 96): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val bgRadius = sizePx * 0.42f

        val (bgColor, strokeColor, iconColor, glowColor) = when (state) {
            RadarState.SCANNING -> Quad(
                Color.argb(72, 56, 189, 248),
                Color.parseColor("#38BDF8"),
                Color.parseColor("#BAE6FD"),
                Color.argb(120, 56, 189, 248)
            )
            RadarState.SUCCESS -> Quad(
                Color.argb(78, 16, 185, 129),
                Color.parseColor("#34D399"),
                Color.parseColor("#A7F3D0"),
                Color.argb(125, 16, 185, 129)
            )
            RadarState.ERROR -> Quad(
                Color.argb(78, 244, 63, 94),
                Color.parseColor("#FB7185"),
                Color.parseColor("#FECDD3"),
                Color.argb(125, 244, 63, 94)
            )
            RadarState.IDLE -> Quad(
                Color.argb(46, 255, 255, 255),
                Color.argb(85, 255, 255, 255),
                Color.argb(225, 248, 250, 252),
                Color.TRANSPARENT
            )
        }

        if (glowColor != Color.TRANSPARENT) {
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = glowColor
            }
            canvas.drawCircle(cx, cy, sizePx * 0.49f, glowPaint)
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = bgColor
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.045f
            color = strokeColor
        }
        canvas.drawCircle(cx, cy, bgRadius, bgPaint)
        canvas.drawCircle(cx, cy, bgRadius, borderPaint)

        // Draw crisp radar symbol inside the circle
        val radarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.055f
            strokeCap = Paint.Cap.ROUND
            color = iconColor
        }
        val outerR = sizePx * 0.24f
        val innerR = sizePx * 0.13f
        canvas.drawCircle(cx, cy, outerR, radarPaint)
        val innerRect = RectF(cx - innerR, cy - innerR, cx + innerR, cy + innerR)
        canvas.drawArc(innerRect, -110f, 220f, false, radarPaint)
        canvas.drawLine(cx, cy, cx + outerR * 0.72f, cy - outerR * 0.72f, radarPaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = iconColor
        }
        canvas.drawCircle(cx, cy, sizePx * 0.05f, dotPaint)
        return bitmap
    }

    fun drawGradientBar(settings: WidgetAppearance, widthPx: Int = 600, heightPx: Int = 36): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val stops = buildStops(settings).reversed()
        val colors = stops.map { it.second }.toIntArray()
        val positions = stops.map { it.first / 100f }.toFloatArray()
        // RTL bar: 100% on the left? Actually in RTL 0% right -> 100% left feels natural.
        val shader = LinearGradient(
            widthPx.toFloat(), 0f, 0f, 0f,
            colors, positions, Shader.TileMode.CLAMP
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
        val r = heightPx / 2f
        canvas.drawRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), r, r, paint)
        return bitmap
    }

    fun drawRing(
        percent: Int,
        charging: Boolean,
        kind: Kind,
        sizePx: Int = 220,
        settings: WidgetAppearance = WidgetAppearance()
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cx = sizePx / 2f
        val cy = sizePx * 0.54f
        val radius = sizePx * 0.36f
        val stroke = sizePx * when (settings.ringThickness.coerceIn(0, 2)) {
            0 -> 0.045f
            2 -> 0.090f
            else -> 0.068f
        }
        val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        val clamped = percent.coerceIn(0, 100)
        val ringColor = if (settings.dynamicColorMode) {
            batteryColor(percent, settings)
        } else {
            if (percent < 0) Color.parseColor("#80868B") else settings.customAccentColor
        }

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            color = Color.argb(65, 255, 255, 255)
        }
        canvas.drawOval(rect, trackPaint)

        if (percent >= 0) {
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                color = ringColor
            }
            for (index in 0..3) {
                val segmentPercent = (clamped - index * 25).coerceIn(0, 25)
                if (segmentPercent <= 0) continue
                val segmentSweep = (segmentPercent / 25f) * 84f
                val segmentStart = -90f + index * 90f + 3f
                canvas.drawArc(rect, segmentStart, segmentSweep, false, arcPaint)
            }
        }

        drawCenterIcon(canvas, kind, cx, cy, sizePx)

        if (settings.showChargingBadge) {
            val badgeY = cy - radius
            val badgeR = sizePx * 0.11f
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = ringColor
            }
            val badgeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = sizePx * 0.02f
                color = Color.parseColor("#202225")
            }
            canvas.drawCircle(cx, badgeY, badgeR, badgeBg)
            canvas.drawCircle(cx, badgeY, badgeR, badgeBorder)

            val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.parseColor("#111315")
            }
            if (charging) {
                val bolt = Path().apply {
                    moveTo(cx + badgeR * 0.15f, badgeY - badgeR * 0.55f)
                    lineTo(cx - badgeR * 0.42f, badgeY + badgeR * 0.08f)
                    lineTo(cx - badgeR * 0.04f, badgeY + badgeR * 0.08f)
                    lineTo(cx - badgeR * 0.18f, badgeY + badgeR * 0.58f)
                    lineTo(cx + badgeR * 0.42f, badgeY - badgeR * 0.06f)
                    lineTo(cx + badgeR * 0.04f, badgeY - badgeR * 0.06f)
                    close()
                }
                canvas.drawPath(bolt, iconPaint)
            } else {
                val bw = badgeR * 0.55f
                val bh = badgeR * 0.75f
                canvas.drawRoundRect(
                    RectF(cx - bw / 2f, badgeY - bh / 2f + badgeR * 0.08f, cx + bw / 2f, badgeY + bh / 2f + badgeR * 0.08f),
                    3f, 3f, iconPaint
                )
                canvas.drawRect(
                    RectF(cx - bw * 0.28f, badgeY - bh / 2f - badgeR * 0.12f, cx + bw * 0.28f, badgeY - bh / 2f + badgeR * 0.08f),
                    iconPaint
                )
            }
        }

        return bitmap
    }

    private fun buildStops(settings: WidgetAppearance): List<Pair<Int, Int>> {
        val start = settings.gradientStartPct.coerceIn(10, 100)
        val red = settings.criticalRedPct.coerceIn(0, (start - 5).coerceAtLeast(0))
        val span = (start - red).coerceAtLeast(1)
        val yellowPct = (red + span * 0.666f).toInt().coerceIn(red + 1, start - 1)
        val orangePct = (red + span * 0.333f).toInt().coerceIn(red, yellowPct)
        return listOf(
            100 to Color.parseColor("#00E676"),
            start to Color.parseColor("#00E676"),
            yellowPct to Color.parseColor("#FFEB3B"),
            orangePct to Color.parseColor("#FF9800"),
            red to Color.parseColor("#F44336"),
            0 to Color.parseColor("#B71C1C")
        )
    }

    fun batteryColor(percent: Int, settings: WidgetAppearance): Int {
        if (percent < 0) return Color.parseColor("#80868B")
        val stops = buildStops(settings)
        val value = percent.coerceIn(0, 100)
        for (i in 0 until stops.lastIndex) {
            val (highPct, highColor) = stops[i]
            val (lowPct, lowColor) = stops[i + 1]
            if (value <= highPct && value >= lowPct) {
                val denom = (highPct - lowPct).coerceAtLeast(1)
                val fraction = (highPct - value).toFloat() / denom.toFloat()
                return blend(highColor, lowColor, fraction)
            }
        }
        return stops.last().second
    }

    private fun blend(from: Int, to: Int, fraction: Float): Int {
        val f = fraction.coerceIn(0f, 1f)
        val a = (Color.alpha(from) + (Color.alpha(to) - Color.alpha(from)) * f).toInt()
        val r = (Color.red(from) + (Color.red(to) - Color.red(from)) * f).toInt()
        val g = (Color.green(from) + (Color.green(to) - Color.green(from)) * f).toInt()
        val b = (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * f).toInt()
        return Color.argb(a, r, g, b)
    }

    private fun drawCenterIcon(canvas: Canvas, kind: Kind, cx: Float, cy: Float, sizePx: Int) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.parseColor("#202124")
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.012f
            color = Color.parseColor("#9AA0A6")
        }
        when (kind) {
            Kind.CASE -> {
                val r = RectF(cx - sizePx * 0.13f, cy - sizePx * 0.1f, cx + sizePx * 0.13f, cy + sizePx * 0.1f)
                canvas.drawRoundRect(r, 12f, 12f, fill)
                canvas.drawRoundRect(r, 12f, 12f, stroke)
                canvas.drawLine(r.left, r.top + r.height() * 0.3f, r.right, r.top + r.height() * 0.3f, stroke)
            }
            Kind.RIGHT_BUD, Kind.LEFT_BUD -> {
                val head = RectF(cx - sizePx * 0.06f, cy - sizePx * 0.13f, cx + sizePx * 0.06f, cy + sizePx * 0.02f)
                val stemOffset = if (kind == Kind.RIGHT_BUD) sizePx * 0.01f else -sizePx * 0.01f
                val stem = RectF(cx - sizePx * 0.03f + stemOffset, cy - sizePx * 0.02f, cx + sizePx * 0.03f + stemOffset, cy + sizePx * 0.15f)
                canvas.drawRoundRect(head, 16f, 16f, fill)
                canvas.drawRoundRect(head, 16f, 16f, stroke)
                canvas.drawRoundRect(stem, 10f, 10f, fill)
                canvas.drawRoundRect(stem, 10f, 10f, stroke)
            }
        }
    }

    private data class Quad(val a: Int, val b: Int, val c: Int, val d: Int)
}
