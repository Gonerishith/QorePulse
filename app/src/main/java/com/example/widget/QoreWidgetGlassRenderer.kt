package com.example.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.data.model.Formatters
import com.example.data.model.UnitSystem
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * High-precision Liquid Glass & Frozen Glass Canvas renderer for QorePulse home screen widgets.
 * All text, pills, icons, and sync orbs are baked directly into crisp ARGB_8888 bitmaps with
 * dynamic text fitting and safe inner insets so nothing ever overflows or drifts out of bounds
 * across launchers, densities, or widget cell aspect ratios.
 */
object QoreWidgetGlassRenderer {

    private const val ACCENT_SLEEP = 0xFF2563EB.toInt()
    private const val ACCENT_HEART = 0xFFE05260.toInt()
    private const val ACCENT_EMERALD = 0xFF10B981.toInt()
    private const val ACCENT_AMBER = 0xFFE8A838.toInt()
    private const val ACCENT_SPO2 = 0xFF0EA5C6.toInt()
    private const val ACCENT_CORAL = 0xFFFF6B4A.toInt()

    // ── Shared Text & Glass Primitives ───────────────────────────────────────

    private fun autoFitTextSize(
        text: String,
        maxSize: Float,
        minSize: Float,
        maxWidth: Float,
        typeface: Typeface
    ): Float {
        if (text.isEmpty() || maxWidth <= 0f) return minSize
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = maxSize
        }
        var size = maxSize
        while (size > minSize && paint.measureText(text) > maxWidth) {
            size -= 1f
            paint.textSize = size
        }
        return size
    }

    private fun drawLiquidGlassCard(
        canvas: Canvas,
        rect: RectF,
        cornerRadius: Float,
        isDark: Boolean,
        tintColor: Int? = null,
        tintStrength: Float = 0.22f
    ) {
        val safeRect = RectF(rect.left + 1.5f, rect.top + 1.5f, rect.right - 1.5f, rect.bottom - 1.5f)
        val safeR = (cornerRadius - 1.5f).coerceAtLeast(8f)
        val clipPath = Path().apply { addRoundRect(safeRect, safeR, safeR, Path.Direction.CW) }

        val topFill = if (isDark) 0xEB1B283C.toInt() else 0xF5F7FBFF.toInt()
        val botFill = if (isDark) 0xF00D1522.toInt() else 0xEBDCE8F6.toInt()
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                safeRect.left, safeRect.top, safeRect.right, safeRect.bottom,
                topFill, botFill, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(safeRect, safeR, safeR, bodyPaint)

        canvas.save()
        canvas.clipPath(clipPath)

        val orbTopLeftColor = if (isDark) Color.argb(44, 175, 210, 255) else Color.argb(145, 255, 255, 255)
        canvas.drawRect(
            safeRect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    safeRect.left + safeRect.width() * 0.16f,
                    safeRect.top + safeRect.height() * 0.08f,
                    safeRect.width() * 0.72f,
                    orbTopLeftColor,
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
        )

        if (tintColor != null) {
            val alpha = (tintStrength * 255).toInt().coerceIn(0, 140)
            canvas.drawRect(
                safeRect,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        safeRect.left + safeRect.width() * 0.78f,
                        safeRect.top + safeRect.height() * 0.24f,
                        safeRect.width() * 0.85f,
                        withAlpha(tintColor, alpha),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
            )
        }

        val sheenTop = if (isDark) Color.argb(24, 232, 244, 255) else Color.argb(110, 255, 255, 255)
        canvas.drawRect(
            safeRect,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    safeRect.left, safeRect.top,
                    safeRect.left + safeRect.width() * 0.35f,
                    safeRect.top + safeRect.height() * 0.45f,
                    sheenTop, Color.TRANSPARENT, Shader.TileMode.CLAMP
                )
            }
        )
        canvas.restore()

        val rimStroke = (safeRect.width() * 0.0042f).coerceIn(2f, 3f)
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = rimStroke
            shader = LinearGradient(
                safeRect.left, safeRect.top, safeRect.right, safeRect.bottom,
                if (isDark) 0x80DCEBFF.toInt() else 0xF8FFFFFF.toInt(),
                if (isDark) 0x336C84A3.toInt() else 0x999EB8D4.toInt(),
                Shader.TileMode.CLAMP
            )
        }
        val rimInset = rimStroke / 2f
        canvas.drawRoundRect(
            RectF(
                safeRect.left + rimInset,
                safeRect.top + rimInset,
                safeRect.right - rimInset,
                safeRect.bottom - rimInset
            ),
            safeR - rimInset,
            safeR - rimInset,
            rimPaint
        )
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun boldTypeface(): Typeface = Typeface.create("sans-serif", Typeface.BOLD)
    private fun mediumTypeface(): Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private fun regularTypeface(): Typeface = Typeface.create("sans-serif", Typeface.NORMAL)

    // ── 1. Sleep Score Semicircle Gauge Widget (self-contained 720×560) ──────

    fun renderSleepScoreHero(snapshot: QoreWidgetSnapshot): Bitmap {
        val w = 720
        val h = 560
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val isDark = snapshot.isDark

        drawLiquidGlassCard(
            canvas = canvas,
            rect = RectF(0f, 0f, w.toFloat(), h.toFloat()),
            cornerRadius = 56f,
            isDark = isDark,
            tintColor = ACCENT_SLEEP,
            tintStrength = if (isDark) 0.24f else 0.14f
        )

        val ink = if (isDark) 0xFFF4F7FC.toInt() else 0xFF0F172A.toInt()
        val inkMuted = if (isDark) 0xFF9EB0C8.toInt() else 0xFF56657A.toInt()

        if (isDark) {
            val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(115, 224, 238, 255) }
            listOf(
                Triple(142f, 44f, 2.2f), Triple(192f, 92f, 1.8f), Triple(68f, 152f, 2.8f),
                Triple(570f, 128f, 2.0f), Triple(638f, 174f, 1.6f), Triple(112f, 218f, 1.5f)
            ).forEach { (sx, sy, sr) -> canvas.drawCircle(sx, sy, sr, starPaint) }
        }

        // Top-left Moon glass orb
        val moonCx = 72f
        val moonCy = 66f
        canvas.drawCircle(
            moonCx, moonCy, 27f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    moonCx - 8f, moonCy - 8f, 34f,
                    if (isDark) 0xFFDCE6F6.toInt() else 0xFF3B82F6.toInt(),
                    if (isDark) 0xFF7B93B5.toInt() else 0xFF1D4ED8.toInt(),
                    Shader.TileMode.CLAMP
                )
            }
        )
        val craterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.argb(55, 70, 90, 125) else Color.argb(65, 255, 255, 255)
        }
        canvas.drawCircle(moonCx - 8f, moonCy - 6f, 6f, craterPaint)
        canvas.drawCircle(moonCx + 9f, moonCy + 4f, 4.8f, craterPaint)
        canvas.drawCircle(moonCx - 2f, moonCy + 11f, 3.6f, craterPaint)

        // Greeting text center (auto-fitted so long names never overlap orbs)
        val greetSize = autoFitTextSize(snapshot.greetingText, 27f, 18f, w - 240f, mediumTypeface())
        canvas.drawText(
            snapshot.greetingText,
            w / 2f,
            75f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0xFFDCE6F5.toInt() else 0xFF334155.toInt()
                textSize = greetSize
                typeface = mediumTypeface()
                textAlign = Paint.Align.CENTER
            }
        )

        // Top-right Profile initials orb
        val avCx = w - 72f
        val avCy = 66f
        canvas.drawCircle(
            avCx, avCy, 27f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    avCx - 25f, avCy - 25f, avCx + 25f, avCy + 25f,
                    if (isDark) 0xFF3B5A86.toInt() else 0xFF60A5FA.toInt(),
                    if (isDark) 0xFF1C2E4A.toInt() else 0xFF2563EB.toInt(),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.drawCircle(
            avCx, avCy, 26f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.2f
                color = Color.argb(if (isDark) 130 else 220, 255, 255, 255)
            }
        )
        canvas.drawText(
            snapshot.userInitials,
            avCx,
            avCy + 7f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 19f
                typeface = boldTypeface()
                textAlign = Paint.Align.CENTER
            }
        )

        // Semicircular 72-tick radial arc gauge
        val gaugeCx = w / 2f
        val gaugeCy = 320f
        val innerR = 160f
        val outerR = 204f
        val tickCount = 72
        val score = snapshot.sleepScore
        val filledTicks = if (score != null) {
            ((score.coerceIn(0, 100) / 100f) * tickCount).roundToInt()
        } else {
            0
        }

        val trackTickColor = if (isDark) Color.argb(72, 160, 185, 220) else Color.argb(70, 71, 85, 105)
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 3.5f
        }
        val glowTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 8.2f
        }

        for (i in 0 until tickCount) {
            val frac = i.toFloat() / (tickCount - 1)
            val rad = (180.0 + frac * 180.0) * PI / 180.0
            val sx = gaugeCx + (innerR * cos(rad)).toFloat()
            val sy = gaugeCy + (innerR * sin(rad)).toFloat()
            val ex = gaugeCx + (outerR * cos(rad)).toFloat()
            val ey = gaugeCy + (outerR * sin(rad)).toFloat()

            if (i < filledTicks) {
                val activeColor = lerpColor(0xFF3B82F6.toInt(), 0xFF38BDF8.toInt(), frac)
                glowTickPaint.color = withAlpha(activeColor, if (isDark) 58 else 40)
                canvas.drawLine(sx, sy, ex, ey, glowTickPaint)
                tickPaint.color = activeColor
                canvas.drawLine(sx, sy, ex, ey, tickPaint)
            } else {
                tickPaint.color = trackTickColor
                canvas.drawLine(sx, sy, ex, ey, tickPaint)
            }
        }

        // Giant Sleep Score readout
        val scoreStr = score?.toString() ?: Formatters.UNAVAILABLE
        canvas.drawText(
            scoreStr,
            gaugeCx,
            gaugeCy - 20f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 114f
                typeface = boldTypeface()
                textAlign = Paint.Align.CENTER
                shader = LinearGradient(
                    gaugeCx, gaugeCy - 108f, gaugeCx, gaugeCy + 10f,
                    if (isDark) 0xFFFFFFFF.toInt() else 0xFF0F172A.toInt(),
                    if (isDark) 0xFFAEC3DF.toInt() else 0xFF334155.toInt(),
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Status dot + label
        val statusColor = when {
            score == null -> inkMuted
            score >= 85 -> ACCENT_EMERALD
            score >= 70 -> ACCENT_SPO2
            score >= 55 -> ACCENT_AMBER
            else -> ACCENT_HEART
        }
        val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xFFE2EBF6.toInt() else 0xFF334155.toInt()
            textSize = 24f
            typeface = mediumTypeface()
        }
        val statusTextW = statusPaint.measureText(snapshot.sleepScoreLabel)
        val dotR = 6.5f
        val statusStartX = gaugeCx - (dotR * 2f + 12f + statusTextW) / 2f
        val statusY = gaugeCy + 24f
        canvas.drawCircle(statusStartX + dotR, statusY - 7.5f, dotR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = statusColor })
        canvas.drawText(snapshot.sleepScoreLabel, statusStartX + dotR * 2f + 12f, statusY, statusPaint)

        // 3 evenly spaced frosted metric chips with safe side margins
        val rowY = 408f
        val marginX = 34f
        val colW = (w - marginX * 2f) / 3f
        val chips = listOf(
            Triple(snapshot.sleepEfficiencyPercent?.let { "$it%" } ?: Formatters.UNAVAILABLE, "Quality", "star"),
            Triple(snapshot.sleepRestorativePercent?.let { "$it%" } ?: Formatters.UNAVAILABLE, "Restorative", "wave"),
            Triple(snapshot.sleepDurationText, "Time Slept", "clock")
        )
        chips.forEachIndexed { idx, (value, label, iconKind) ->
            val colLeft = marginX + colW * idx
            val cx = colLeft + 30f
            val cy = rowY
            canvas.drawCircle(
                cx, cy, 27f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDark) Color.argb(122, 42, 58, 82) else Color.argb(175, 255, 255, 255)
                }
            )
            canvas.drawCircle(
                cx, cy, 26f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.8f
                    color = if (isDark) Color.argb(95, 195, 220, 255) else Color.argb(185, 148, 175, 208)
                }
            )
            val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.4f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = if (isDark) 0xFFDCE8F8.toInt() else ACCENT_SLEEP
            }
            when (iconKind) {
                "star" -> drawStarOutline(canvas, cx, cy, 11.5f, iconPaint)
                "wave" -> drawMiniCurveIcon(canvas, cx, cy, 11f, iconPaint)
                else -> drawClockIcon(canvas, cx, cy, 11f, iconPaint)
            }

            val maxChipTextW = colW - 76f
            val valSize = autoFitTextSize(value, 24f, 17f, maxChipTextW, boldTypeface())
            canvas.drawText(
                value,
                cx + 38f,
                cy - 3f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink
                    textSize = valSize
                    typeface = boldTypeface()
                }
            )
            canvas.drawText(
                label,
                cx + 38f,
                cy + 19f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = inkMuted
                    textSize = 18f
                    typeface = regularTypeface()
                }
            )
        }

        // Bottom Liquid Glass dock track + baked-in labels + active pill + sync orb (zero overlay drift!)
        val dockTop = 468f
        val dockBot = 532f
        val dockLeft = 32f
        val dockRight = w - 114f
        val dockRect = RectF(dockLeft, dockTop, dockRight, dockBot)
        val dockR = (dockBot - dockTop) / 2f

        canvas.drawRoundRect(
            dockRect, dockR, dockR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) Color.argb(150, 14, 21, 34) else Color.argb(175, 222, 234, 248)
            }
        )
        canvas.drawRoundRect(
            dockRect, dockR, dockR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.8f
                color = if (isDark) Color.argb(80, 175, 206, 245) else Color.argb(200, 255, 255, 255)
            }
        )

        val tabLabels = listOf("Sleep", "Vitals", "Activity")
        val tabW = dockRect.width() / 3f
        val activePad = 7f
        val activePill = RectF(
            dockLeft + activePad,
            dockTop + activePad,
            dockLeft + tabW - activePad,
            dockBot - activePad
        )
        canvas.drawRoundRect(
            activePill, activePill.height() / 2f, activePill.height() / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    activePill.left, activePill.top, activePill.right, activePill.bottom,
                    0xFF2563EB.toInt(), 0xFF1D4ED8.toInt(), Shader.TileMode.CLAMP
                )
            }
        )
        canvas.drawRoundRect(
            activePill, activePill.height() / 2f, activePill.height() / 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.4f
                color = Color.argb(95, 255, 255, 255)
            }
        )

        tabLabels.forEachIndexed { idx, label ->
            val tCx = dockLeft + tabW * idx + tabW / 2f
            val isSelected = idx == 0
            canvas.drawText(
                label,
                tCx,
                dockRect.centerY() + 7.5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isSelected) Color.WHITE else inkMuted
                    textSize = 21f
                    typeface = if (isSelected) boldTypeface() else mediumTypeface()
                    textAlign = Paint.Align.CENTER
                }
            )
        }

        // Sync circular glass orb aligned EXACTLY to dock centerY
        val syncR = dockR
        val syncCx = w - 32f - syncR
        val syncCy = dockRect.centerY()
        canvas.drawCircle(
            syncCx, syncCy, syncR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    syncCx - 10f, syncCy - 12f, syncR * 1.4f,
                    if (isDark) 0xFF93B4E4.toInt() else 0xFF60A5FA.toInt(),
                    if (isDark) 0xFF3E5B8C.toInt() else 0xFF2563EB.toInt(),
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.drawCircle(
            syncCx, syncCy, syncR - 1f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = Color.argb(if (isDark) 155 else 225, 255, 255, 255)
            }
        )
        drawRefreshIcon(canvas, syncCx, syncCy, 12.5f, Color.WHITE)

        return bmp
    }

    // ── 2. Walk / Steps Progress & Pulse Widget (self-contained 720×380) ─────

    fun renderWalkStepsWidget(snapshot: QoreWidgetSnapshot): Bitmap {
        val w = 720
        val h = 380
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val isDark = snapshot.isDark

        drawLiquidGlassCard(
            canvas = canvas,
            rect = RectF(0f, 0f, w.toFloat(), h.toFloat()),
            cornerRadius = 52f,
            isDark = isDark,
            tintColor = ACCENT_CORAL,
            tintStrength = if (isDark) 0.16f else 0.10f
        )

        val ink = if (isDark) 0xFFF5F8FC.toInt() else 0xFF0F172A.toInt()
        val inkMuted = if (isDark) 0xFF9AA8BC.toInt() else 0xFF5A687D.toInt()

        // Top-left circular Walk glass badge
        val badgeCx = 68f
        val badgeCy = 66f
        canvas.drawCircle(
            badgeCx, badgeCy, 32f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) Color.argb(56, 200, 218, 242) else Color.argb(200, 255, 255, 255)
            }
        )
        canvas.drawCircle(
            badgeCx, badgeCy, 31f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.8f
                color = if (isDark) Color.argb(85, 220, 236, 255) else Color.argb(200, 255, 255, 255)
            }
        )
        drawWalkingPersonIcon(canvas, badgeCx, badgeCy, 1.0f, if (isDark) Color.WHITE else ACCENT_CORAL)

        // Baked-in frosted sync orb top-right (prevents floating XML button overlap!)
        val syncCx = w - 60f
        val syncCy = 64f
        val syncR = 24f
        canvas.drawCircle(
            syncCx, syncCy, syncR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) Color.argb(72, 175, 202, 238) else Color.argb(200, 255, 255, 255)
            }
        )
        canvas.drawCircle(
            syncCx, syncCy, syncR - 1f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
                color = if (isDark) Color.argb(95, 220, 236, 255) else Color.argb(220, 148, 175, 208)
            }
        )
        drawRefreshIcon(canvas, syncCx, syncCy, 10f, if (isDark) Color.WHITE else 0xFF334155.toInt())

        // Sync timestamp positioned cleanly to the left of the sync orb
        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 19f
            typeface = mediumTypeface()
            textAlign = Paint.Align.RIGHT
        }
        val timeRight = syncCx - syncR - 16f
        canvas.drawText(snapshot.syncTimeShort, timeRight, 71f, timePaint)
        val timeW = timePaint.measureText(snapshot.syncTimeShort)

        // Title + Streak Days (auto-fit so it never touches sync timestamp)
        val maxHeaderW = (timeRight - timeW - 16f - 116f).coerceAtLeast(120f)
        canvas.drawText(
            "Steps",
            116f,
            61f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 29f
                typeface = boldTypeface()
            }
        )
        val streakText = if (snapshot.stepStreakDays > 0) {
            "Streak ${snapshot.stepStreakDays}d · ${snapshot.stepGoalBadgeText}"
        } else {
            snapshot.stepGoalText
        }
        val streakSize = autoFitTextSize(streakText, 19f, 14f, maxHeaderW, mediumTypeface())
        canvas.drawText(
            streakText,
            116f,
            88f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = streakSize
                typeface = mediumTypeface()
            }
        )

        // Diagonal-striped Liquid Glass horizontal progress bar
        val barRect = RectF(34f, 122f, w - 34f, 180f)
        val barR = 16f
        canvas.drawRoundRect(
            barRect, barR, barR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) Color.argb(122, 20, 28, 42) else Color.argb(130, 198, 214, 232)
            }
        )

        val frac = (snapshot.stepProgressPercent / 100f).coerceIn(0f, 1f)
        if (frac > 0.01f) {
            val fillRight = barRect.left + (barRect.width() * frac).coerceAtLeast(22f)
            val fillRect = RectF(barRect.left, barRect.top, fillRight, barRect.bottom)
            val fillClip = Path().apply { addRoundRect(fillRect, barR, barR, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(fillClip)

            canvas.drawRect(
                fillRect,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        fillRect.left, fillRect.top, fillRect.right, fillRect.bottom,
                        0xFFFF5E3A.toInt(), 0xFFFF884D.toInt(), Shader.TileMode.CLAMP
                    )
                }
            )
            val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(62, 255, 255, 255)
                strokeWidth = 8.5f
            }
            var sx = barRect.left - 80f
            while (sx < fillRight + 80f) {
                canvas.drawLine(sx, barRect.bottom + 8f, sx + 48f, barRect.top - 8f, stripePaint)
                sx += 24f
            }
            canvas.restore()

            val capX = fillRight.coerceIn(barRect.left + 6f, barRect.right - 6f)
            canvas.drawLine(
                capX, barRect.top - 7f, capX, barRect.bottom + 7f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(125, 255, 118, 72)
                    strokeWidth = 14f
                    strokeCap = Paint.Cap.ROUND
                }
            )
            canvas.drawLine(
                capX, barRect.top - 5f, capX, barRect.bottom + 5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFFF6B42.toInt()
                    strokeWidth = 7f
                    strokeCap = Paint.Cap.ROUND
                }
            )
        }

        // Giant Steps count readout (auto-fitted so wide step totals never collide with waveform)
        val waveLeft = 456f
        val maxStepsWidth = waveLeft - 38f - 98f
        val stepsSize = autoFitTextSize(snapshot.stepsText, 66f, 40f, maxStepsWidth, boldTypeface())
        val stepsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = stepsSize
            typeface = boldTypeface()
        }
        canvas.drawText(snapshot.stepsText, 38f, 258f, stepsPaint)
        val stepsW = stepsPaint.measureText(snapshot.stepsText)
        canvas.drawText(
            "Steps",
            38f + stepsW + 14f,
            256f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 23f
                typeface = mediumTypeface()
            }
        )

        // Glowing mini HR waveform sparkline + latest BPM on right
        val waveRight = w - 38f
        val waveTop = 198f
        val waveBot = 256f
        val hrVals = snapshot.todayHrWaveValues

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.argb(30, 180, 200, 230) else Color.argb(35, 100, 116, 139)
            strokeWidth = 1f
        }
        for (g in 0..2) {
            val gy = waveTop + (waveBot - waveTop) * (g / 2f)
            canvas.drawLine(waveLeft, gy, waveRight, gy, gridPaint)
        }

        if (hrVals.size >= 2) {
            val minV = hrVals.minOrNull() ?: 0.0
            val maxV = hrVals.maxOrNull() ?: 1.0
            val span = (maxV - minV).coerceAtLeast(4.0)
            val path = Path()
            val pts = hrVals.mapIndexed { idx, v ->
                val x = waveLeft + (idx.toFloat() / (hrVals.size - 1)) * (waveRight - waveLeft)
                val n = ((v - minV) / span).toFloat().coerceIn(0.08f, 0.92f)
                x to (waveBot - n * (waveBot - waveTop))
            }
            path.moveTo(pts.first().first, pts.first().second)
            for (i in 0 until pts.lastIndex) {
                val p0 = pts[i]
                val p1 = pts[i + 1]
                val midX = (p0.first + p1.first) / 2f
                path.cubicTo(midX, p0.second, midX, p1.second, p1.first, p1.second)
            }
            canvas.drawPath(
                path,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 9.5f
                    strokeCap = Paint.Cap.ROUND
                    color = Color.argb(72, 255, 107, 74)
                }
            )
            canvas.drawPath(
                path,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3.8f
                    strokeCap = Paint.Cap.ROUND
                    shader = LinearGradient(
                        waveLeft, 0f, waveRight, 0f,
                        0x66FF6B4A.toInt(), ACCENT_CORAL, Shader.TileMode.CLAMP
                    )
                }
            )
        }

        val bpmStr = snapshot.latestHrBpm?.let { "${it.roundToInt()}" } ?: Formatters.UNAVAILABLE
        canvas.drawText(
            "$bpmStr BPM",
            waveRight,
            280f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 23f
                typeface = boldTypeface()
                textAlign = Paint.Align.RIGHT
            }
        )

        // Bottom Frosted Pill Strip (Distance | Active Time | Calories)
        val pillRect = RectF(32f, 294f, w - 32f, h - 24f)
        canvas.drawRoundRect(
            pillRect, 28f, 28f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) Color.argb(122, 22, 32, 48) else Color.argb(175, 255, 255, 255)
            }
        )
        canvas.drawRoundRect(
            pillRect, 28f, 28f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
                color = if (isDark) Color.argb(65, 185, 210, 245) else Color.argb(200, 255, 255, 255)
            }
        )

        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.argb(55, 190, 210, 240) else Color.argb(60, 100, 116, 139)
            strokeWidth = 1.5f
        }
        val colW = pillRect.width() / 3f
        canvas.drawLine(pillRect.left + colW, pillRect.top + 13f, pillRect.left + colW, pillRect.bottom - 13f, divPaint)
        canvas.drawLine(pillRect.left + colW * 2f, pillRect.top + 13f, pillRect.left + colW * 2f, pillRect.bottom - 13f, divPaint)

        val distParts = if (snapshot.distanceText == Formatters.UNAVAILABLE) {
            Formatters.UNAVAILABLE to (if (snapshot.unitSystem == UnitSystem.IMPERIAL) "mi" else "km")
        } else {
            val tokens = snapshot.distanceText.split(" ")
            tokens.firstOrNull().orEmpty() to tokens.drop(1).joinToString(" ")
        }
        val minVal = snapshot.activeMinutesToday?.toString() ?: Formatters.UNAVAILABLE
        val kcalVal = snapshot.activeCaloriesKcal?.let { Formatters.formatInt(it) } ?: Formatters.UNAVAILABLE

        val statCols = listOf(
            Triple(distParts.first, distParts.second, "route"),
            Triple(minVal, "min", "clock"),
            Triple(kcalVal, "kcal", "flame")
        )
        statCols.forEachIndexed { idx, (value, unit, iconKind) ->
            val left = pillRect.left + colW * idx + 28f
            val cy = pillRect.centerY()
            val icPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.4f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = inkMuted
            }
            when (iconKind) {
                "route" -> drawMiniRouteIcon(canvas, left + 12f, cy, icPaint)
                "clock" -> drawClockIcon(canvas, left + 12f, cy, 11f, icPaint)
                else -> drawFlameOutline(canvas, left + 12f, cy, 11f, icPaint)
            }
            val valSize = autoFitTextSize(value, 23f, 16f, colW - 84f, boldTypeface())
            canvas.drawText(
                value,
                left + 36f,
                cy - 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink
                    textSize = valSize
                    typeface = boldTypeface()
                }
            )
            canvas.drawText(
                unit,
                left + 36f,
                cy + 19f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = inkMuted
                    textSize = 17f
                    typeface = regularTypeface()
                }
            )
        }

        return bmp
    }

    // ── 3. Heart Rate Split-Glass Hero Widget (440×440) ──────────────────────

    fun renderHeartRateSplitWidget(snapshot: QoreWidgetSnapshot): Bitmap {
        val w = 440
        val h = 440
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val isDark = snapshot.isDark
        val cornerR = 64f
        val fullRect = RectF(1.5f, 1.5f, w - 1.5f, h - 1.5f)
        val splitY = h * 0.62f

        val clipPath = Path().apply { addRoundRect(fullRect, cornerR, cornerR, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clipPath)

        canvas.drawRect(
            0f, 0f, w.toFloat(), splitY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, splitY,
                    if (isDark) 0xEE1A1219.toInt() else 0xF5FFF7F8.toInt(),
                    if (isDark) 0xF20D1017.toInt() else 0xEEFFEBEF.toInt(),
                    Shader.TileMode.CLAMP
                )
            }
        )

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.argb(18, 255, 255, 255) else Color.argb(22, 217, 56, 72)
        }
        var dx = 22f
        while (dx < w) {
            var dy = 20f
            while (dy < splitY) {
                canvas.drawCircle(dx, dy, 1.8f, dotPaint)
                dy += 24f
            }
            dx += 24f
        }

        canvas.drawRect(
            0f, 0f, w.toFloat(), h.toFloat(),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w / 2f, splitY + 8f, w * 0.56f,
                    Color.argb(if (isDark) 92 else 68, 232, 93, 108),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
        )

        canvas.drawRect(
            0f, splitY, w.toFloat(), h.toFloat(),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, splitY, 0f, h.toFloat(),
                    if (isDark) 0xE61F2532.toInt() else 0xE8F1F5FA.toInt(),
                    if (isDark) 0xED131822.toInt() else 0xE4E1E9F4.toInt(),
                    Shader.TileMode.CLAMP
                )
            }
        )

        canvas.drawLine(
            0f, splitY, w.toFloat(), splitY,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, splitY, w.toFloat(), splitY,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.argb(if (isDark) 175 else 190, 255, 130, 142),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0.05f, 0.5f, 0.95f),
                    Shader.TileMode.CLAMP
                )
                strokeWidth = 3f
            }
        )
        canvas.restore()

        canvas.drawRoundRect(
            fullRect, cornerR, cornerR,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.6f
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    if (isDark) 0x80F2D8DC.toInt() else 0xF8FFFFFF.toInt(),
                    if (isDark) 0x3058657A.toInt() else 0x99B4C2D4.toInt(),
                    Shader.TileMode.CLAMP
                )
            }
        )

        val ink = if (isDark) 0xFFF8FAFC.toInt() else 0xFF0F172A.toInt()
        val inkMuted = if (isDark) 0xFF98A4B8.toInt() else 0xFF5A687D.toInt()

        canvas.drawText(
            "Heart rate",
            36f,
            72f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDark) 0xFFF47B86.toInt() else ACCENT_HEART
                textSize = 30f
                typeface = boldTypeface()
            }
        )
        drawHeartFilled(canvas, w - 56f, 61f, 18f, if (isDark) 0xFFF47B86.toInt() else ACCENT_HEART)

        val tsSize = autoFitTextSize(snapshot.latestHrTimestampText, 20f, 15f, w - 72f, mediumTypeface())
        canvas.drawText(
            snapshot.latestHrTimestampText,
            36f,
            106f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = tsSize
                typeface = mediumTypeface()
            }
        )

        val primaryBpm = snapshot.heartPrimaryBpm?.let { "${it.roundToInt()}" } ?: Formatters.UNAVAILABLE
        val bpmSize = autoFitTextSize(primaryBpm, 96f, 58f, 260f, mediumTypeface())
        val bpmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = bpmSize
            typeface = mediumTypeface()
        }
        canvas.drawText(primaryBpm, 34f, 222f, bpmPaint)
        canvas.drawText(
            "BPM",
            34f + bpmPaint.measureText(primaryBpm) + 12f,
            218f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 27f
                typeface = mediumTypeface()
            }
        )

        canvas.drawText(
            "Average",
            36f,
            splitY + 46f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 24f
                typeface = mediumTypeface()
            }
        )

        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(inkMuted, 215)
            textSize = 20f
            typeface = regularTypeface()
        }
        val avgUnitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkMuted
            textSize = 18f
            typeface = mediumTypeface()
        }

        val wkStr = snapshot.heartWeeklyAvgBpm?.let { "${it.roundToInt()}" } ?: Formatters.UNAVAILABLE
        val wkSize = autoFitTextSize(wkStr, 44f, 28f, 118f, mediumTypeface())
        val wkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = wkSize
            typeface = mediumTypeface()
        }
        canvas.drawText("Weekly", 36f, splitY + 80f, lblPaint)
        canvas.drawText(wkStr, 36f, splitY + 130f, wkPaint)
        canvas.drawText("BPM", 36f + wkPaint.measureText(wkStr) + 8f, splitY + 128f, avgUnitPaint)

        val col2X = 230f
        val moStr = snapshot.heartMonthlyAvgBpm?.let { "${it.roundToInt()}" } ?: Formatters.UNAVAILABLE
        val moSize = autoFitTextSize(moStr, 44f, 28f, 118f, mediumTypeface())
        val moPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = moSize
            typeface = mediumTypeface()
        }
        canvas.drawText("Monthly", col2X, splitY + 80f, lblPaint)
        canvas.drawText(moStr, col2X, splitY + 130f, moPaint)
        canvas.drawText("BPM", col2X + moPaint.measureText(moStr) + 8f, splitY + 128f, avgUnitPaint)

        return bmp
    }

    // ── 4. 2×2 Daily Summary Mini-Bento Tiles (340×196) ──────────────────────

    fun renderBentoRingTile(
        title: String,
        valueText: String,
        unitText: String,
        progress: Float,
        accentColor: Int,
        isDark: Boolean,
        iconKind: String
    ): Bitmap {
        val w = 340
        val h = 196
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawLiquidGlassCard(
            canvas = canvas,
            rect = RectF(0f, 0f, w.toFloat(), h.toFloat()),
            cornerRadius = 40f,
            isDark = isDark,
            tintColor = accentColor,
            tintStrength = if (isDark) 0.22f else 0.12f
        )

        val ink = if (isDark) 0xFFF4F7FC.toInt() else 0xFF0F172A.toInt()
        val inkMuted = if (isDark) 0xFF9AA8BC.toInt() else 0xFF5A687D.toInt()

        when (iconKind) {
            "flame" -> drawFlameFilled(canvas, 38f, 44f, 14f, accentColor)
            "drop" -> drawDropFilled(canvas, 38f, 44f, 14f, accentColor)
            else -> canvas.drawCircle(38f, 44f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor })
        }
        canvas.drawText(
            title,
            62f,
            52f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 26f
                typeface = mediumTypeface()
            }
        )

        val maxValW = 182f
        val valSize = autoFitTextSize(valueText, 42f, 26f, maxValW, boldTypeface())
        canvas.drawText(
            valueText,
            26f,
            132f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (valueText == Formatters.UNAVAILABLE) inkMuted else ink
                textSize = valSize
                typeface = boldTypeface()
            }
        )
        canvas.drawText(
            unitText,
            28f,
            162f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 21f
                typeface = regularTypeface()
            }
        )

        val rCx = w - 66f
        val rCy = 126f
        val r = 40f
        val stroke = 12.5f
        val ringRect = RectF(rCx - r, rCy - r, rCx + r, rCy + r)
        canvas.drawArc(
            ringRect, 0f, 360f, false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                color = withAlpha(accentColor, if (isDark) 58 else 48)
            }
        )
        val sweep = (progress.coerceIn(0f, 1f) * 360f).coerceAtLeast(if (progress > 0f) 10f else 0f)
        if (sweep > 0f) {
            canvas.drawArc(
                ringRect, -90f, sweep, false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = stroke
                    strokeCap = Paint.Cap.ROUND
                    color = accentColor
                }
            )
        }

        return bmp
    }

    fun renderBentoSleepBarsTile(
        durationHoursText: String,
        weekMinutes: List<Int?>,
        isDark: Boolean
    ): Bitmap {
        val w = 340
        val h = 196
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val accent = ACCENT_AMBER
        drawLiquidGlassCard(
            canvas = canvas,
            rect = RectF(0f, 0f, w.toFloat(), h.toFloat()),
            cornerRadius = 40f,
            isDark = isDark,
            tintColor = accent,
            tintStrength = if (isDark) 0.20f else 0.12f
        )

        val ink = if (isDark) 0xFFF4F7FC.toInt() else 0xFF0F172A.toInt()
        val inkMuted = if (isDark) 0xFF9AA8BC.toInt() else 0xFF5A687D.toInt()

        drawMoonFilled(canvas, 38f, 44f, 12f, accent)
        canvas.drawText(
            "Sleep",
            62f,
            52f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 26f
                typeface = mediumTypeface()
            }
        )

        val valSize = autoFitTextSize(durationHoursText, 42f, 26f, 152f, boldTypeface())
        canvas.drawText(
            durationHoursText,
            26f,
            132f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (durationHoursText == Formatters.UNAVAILABLE) inkMuted else ink
                textSize = valSize
                typeface = boldTypeface()
            }
        )
        canvas.drawText(
            "hrs",
            28f,
            162f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 21f
                typeface = regularTypeface()
            }
        )

        val chartLeft = 196f
        val chartRight = w - 26f
        val chartTop = 94f
        val chartBot = 166f
        val bars = if (weekMinutes.size == 7) weekMinutes else List(7) { null }
        val maxMin = (bars.filterNotNull().maxOrNull() ?: 480).coerceAtLeast(300).toFloat()
        val activeIdx = bars.indexOfLast { it != null }
        val slotW = (chartRight - chartLeft) / 7f
        val barW = slotW * 0.54f

        bars.forEachIndexed { idx, mins ->
            val bx = chartLeft + idx * slotW + (slotW - barW) / 2f
            val hFrac = if (mins != null) (mins / maxMin).coerceIn(0.18f, 1f) else 0.14f
            val topY = chartBot - (chartBot - chartTop) * hFrac
            canvas.drawRoundRect(
                RectF(bx, topY, bx + barW, chartBot),
                barW / 2f,
                barW / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = when {
                        mins == null -> withAlpha(accent, if (isDark) 38 else 32)
                        idx == activeIdx -> accent
                        else -> withAlpha(accent, if (isDark) 115 else 85)
                    }
                }
            )
        }

        return bmp
    }

    fun renderBentoTrendTile(
        title: String,
        valueText: String,
        unitText: String,
        values: List<Double>,
        accentColor: Int,
        isDark: Boolean
    ): Bitmap {
        val w = 340
        val h = 196
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawLiquidGlassCard(
            canvas = canvas,
            rect = RectF(0f, 0f, w.toFloat(), h.toFloat()),
            cornerRadius = 40f,
            isDark = isDark,
            tintColor = accentColor,
            tintStrength = if (isDark) 0.22f else 0.12f
        )

        val ink = if (isDark) 0xFFF4F7FC.toInt() else 0xFF0F172A.toInt()
        val inkMuted = if (isDark) 0xFF9AA8BC.toInt() else 0xFF5A687D.toInt()

        canvas.drawRoundRect(
            RectF(26f, 34f, 50f, 54f), 7f, 7f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
        )
        canvas.drawText(
            title,
            62f,
            52f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ink
                textSize = 26f
                typeface = mediumTypeface()
            }
        )

        val valSize = autoFitTextSize(valueText, 42f, 26f, 146f, boldTypeface())
        canvas.drawText(
            valueText,
            26f,
            132f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (valueText == Formatters.UNAVAILABLE) inkMuted else ink
                textSize = valSize
                typeface = boldTypeface()
            }
        )
        canvas.drawText(
            unitText,
            28f,
            162f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkMuted
                textSize = 21f
                typeface = regularTypeface()
            }
        )

        val cLeft = 186f
        val cRight = w - 24f
        val cTop = 98f
        val cBot = 166f
        if (values.size >= 2) {
            val minV = values.minOrNull() ?: 0.0
            val maxV = values.maxOrNull() ?: 1.0
            val span = (maxV - minV).coerceAtLeast(0.5)
            val pts = values.mapIndexed { idx, v ->
                val x = cLeft + (idx.toFloat() / (values.size - 1)) * (cRight - cLeft)
                val n = ((v - minV) / span).toFloat().coerceIn(0.08f, 0.92f)
                x to (cBot - n * (cBot - cTop))
            }
            val line = Path().apply {
                moveTo(pts.first().first, pts.first().second)
                for (i in 0 until pts.lastIndex) {
                    val p0 = pts[i]
                    val p1 = pts[i + 1]
                    val midX = (p0.first + p1.first) / 2f
                    cubicTo(midX, p0.second, midX, p1.second, p1.first, p1.second)
                }
            }
            val fill = Path(line).apply {
                lineTo(pts.last().first, cBot)
                lineTo(pts.first().first, cBot)
                close()
            }
            canvas.drawPath(
                fill,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, cTop, 0f, cBot,
                        withAlpha(accentColor, if (isDark) 96 else 72),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
            )
            canvas.drawPath(
                line,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 4.2f
                    strokeCap = Paint.Cap.ROUND
                    color = accentColor
                }
            )
        } else {
            canvas.drawLine(
                cLeft, cBot - 16f, cRight, cBot - 16f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(accentColor, 65)
                    strokeWidth = 3f
                    strokeCap = Paint.Cap.ROUND
                }
            )
        }

        return bmp
    }

    // ── Vector Icon Helpers ──────────────────────────────────────────────────

    private fun drawRefreshIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = (r * 0.24f).coerceIn(2.2f, 3.2f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val arcRect = RectF(cx - r, cy - r, cx + r, cy + r)
        canvas.drawArc(arcRect, -35f, -290f, false, paint)

        val rad = (-35.0) * PI / 180.0
        val ax = cx + (r * cos(rad)).toFloat()
        val ay = cy + (r * sin(rad)).toFloat()
        val arrow = Path().apply {
            moveTo(ax - r * 0.65f, ay - r * 0.2f)
            lineTo(ax + r * 0.04f, ay + r * 0.14f)
            lineTo(ax + r * 0.12f, ay - r * 0.62f)
        }
        canvas.drawPath(arrow, paint)
    }

    private fun drawStarOutline(canvas: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val path = Path()
        for (i in 0 until 10) {
            val angle = -PI / 2.0 + i * PI / 5.0
            val rad = if (i % 2 == 0) r else r * 0.45f
            val x = cx + (rad * cos(angle)).toFloat()
            val y = cy + (rad * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        canvas.drawPath(path, paint)
    }

    private fun drawMiniCurveIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val path = Path().apply {
            moveTo(cx - r, cy - r * 0.6f)
            lineTo(cx - r, cy + r * 0.7f)
            lineTo(cx + r, cy + r * 0.7f)
            moveTo(cx - r * 0.7f, cy + r * 0.35f)
            cubicTo(cx - r * 0.2f, cy - r * 0.5f, cx + r * 0.2f, cy + r * 0.3f, cx + r * 0.85f, cy - r * 0.55f)
        }
        canvas.drawPath(path, paint)
    }

    private fun drawClockIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        canvas.drawCircle(cx, cy, r, paint)
        canvas.drawLine(cx, cy, cx, cy - r * 0.55f, paint)
        canvas.drawLine(cx, cy, cx + r * 0.45f, cy + r * 0.15f, paint)
    }

    private fun drawMiniRouteIcon(canvas: Canvas, cx: Float, cy: Float, paint: Paint) {
        val path = Path().apply {
            moveTo(cx - 8f, cy + 8f)
            cubicTo(cx - 12f, cy - 2f, cx + 10f, cy + 4f, cx + 8f, cy - 8f)
        }
        canvas.drawPath(path, paint)
        canvas.drawCircle(cx - 8f, cy + 8f, 2.5f, paint)
        canvas.drawCircle(cx + 8f, cy - 8f, 2.5f, paint)
    }

    private fun drawFlameOutline(canvas: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val path = Path().apply {
            moveTo(cx, cy - r)
            cubicTo(cx + r * 0.9f, cy - r * 0.1f, cx + r * 0.9f, cy + r, cx, cy + r)
            cubicTo(cx - r * 0.9f, cy + r, cx - r * 0.9f, cy - r * 0.1f, cx, cy - r)
            close()
        }
        canvas.drawPath(path, paint)
    }

    private fun drawFlameFilled(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        drawFlameOutline(canvas, cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    private fun drawDropFilled(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val path = Path().apply {
            moveTo(cx, cy - r)
            cubicTo(cx + r * 0.85f, cy + r * 0.1f, cx + r * 0.85f, cy + r, cx, cy + r)
            cubicTo(cx - r * 0.85f, cy + r, cx - r * 0.85f, cy + r * 0.1f, cx, cy - r)
            close()
        }
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    private fun drawMoonFilled(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val path = Path().apply {
            moveTo(cx + r * 0.25f, cy - r)
            cubicTo(cx - r * 0.9f, cy - r * 0.85f, cx - r * 0.95f, cy + r * 0.85f, cx + r * 0.35f, cy + r)
            cubicTo(cx - r * 0.2f, cy + r * 0.6f, cx - r * 0.25f, cy - r * 0.55f, cx + r * 0.25f, cy - r)
            close()
        }
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    private fun drawHeartFilled(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val path = Path().apply {
            moveTo(cx, cy + r * 0.85f)
            cubicTo(cx - r * 1.25f, cy + r * 0.05f, cx - r * 1.1f, cy - r * 0.95f, cx, cy - r * 0.32f)
            cubicTo(cx + r * 1.1f, cy - r * 0.95f, cx + r * 1.25f, cy + r * 0.05f, cx, cy + r * 0.85f)
            close()
        }
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    private fun drawWalkingPersonIcon(canvas: Canvas, cx: Float, cy: Float, scale: Float, color: Int) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = 4.4f * scale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawCircle(cx + 3f * scale, cy - 13f * scale, 4.4f * scale, fill)
        canvas.drawLine(cx + 2f * scale, cy - 6.5f * scale, cx - 1f * scale, cy + 5f * scale, stroke)
        canvas.drawLine(cx + 1.5f * scale, cy - 4f * scale, cx - 9f * scale, cy + 1f * scale, stroke)
        canvas.drawLine(cx + 1.5f * scale, cy - 4f * scale, cx + 10f * scale, cy + 2f * scale, stroke)
        canvas.drawLine(cx - 1f * scale, cy + 5f * scale, cx - 8.5f * scale, cy + 16f * scale, stroke)
        canvas.drawLine(cx - 1f * scale, cy + 5f * scale, cx + 8f * scale, cy + 16f * scale, stroke)
    }

    private fun lerpColor(start: Int, end: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        val a = (Color.alpha(start) + (Color.alpha(end) - Color.alpha(start)) * f).toInt()
        val r = (Color.red(start) + (Color.red(end) - Color.red(start)) * f).toInt()
        val g = (Color.green(start) + (Color.green(end) - Color.green(start)) * f).toInt()
        val b = (Color.blue(start) + (Color.blue(end) - Color.blue(start)) * f).toInt()
        return Color.argb(a, r, g, b)
    }
}
