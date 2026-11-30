package com.ngstudio.brainlogic.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Hand-drawn vector icons (24×24 design grid), so every icon is crisp and on-theme. */
enum class Ico {
    COIN, STAR, STAR_EMPTY, HEART, HEART_EMPTY, GEAR, LOCK, PLAY, MAP, ARCADE, STORE, TROPHY, PROFILE, CLOSE, BACK,
    MUSIC, SOUND, VIBRATE, SPARKLE, SHIELD, SNOW, EYE, GIFT, CALENDAR, WHEEL, CHEST, CHECK, DOC, PRIVACY, BOLT,
    TARGET, FLAME, CROWN, PAUSE, RESTART, PLUS, INFO, CHART, PALETTE, BRUSH, BURST, GAUGE, HOME,
}

@Composable
fun VIcon(icon: Ico, size: Dp, tint: Color = Color.White, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val k = this.size.minDimension / 24f
        scale(k, k, pivot = Offset.Zero) { drawIcon(icon, tint) }
    }
}

private fun path(block: Path.() -> Unit) = Path().apply(block)

private fun star(cx: Float, cy: Float, ro: Float, ri: Float, points: Int = 5): Path = path {
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) ro else ri
        val a = -PI / 2 + i * PI / points
        val x = cx + (r * cos(a)).toFloat(); val y = cy + (r * sin(a)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private val heartPath = path {
    moveTo(12f, 21f); cubicTo(5f, 16.5f, 2f, 12.5f, 2f, 8.6f); cubicTo(2f, 5.5f, 4.4f, 3.2f, 7.3f, 3.2f)
    cubicTo(9.2f, 3.2f, 10.9f, 4.2f, 12f, 5.9f); cubicTo(13.1f, 4.2f, 14.8f, 3.2f, 16.7f, 3.2f)
    cubicTo(19.6f, 3.2f, 22f, 5.5f, 22f, 8.6f); cubicTo(22f, 12.5f, 19f, 16.5f, 12f, 21f); close()
}

fun DrawScope.drawIcon(icon: Ico, tint: Color) {
    val sw = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (icon) {
        Ico.COIN -> {
            drawCircle(Color(0xFFB8740A), 10.5f, Offset(12f, 12.6f))
            drawCircle(Brush.linearGradient(listOf(Color(0xFFFFF1A8), Color(0xFFFFC83D), Color(0xFFE89B12)), Offset(4f, 2f), Offset(20f, 20f)), 10f, Offset(12f, 11.6f))
            drawCircle(Color(0xFFE08A0A), 6.8f, Offset(12f, 11.6f), style = Stroke(1.4f))
            drawPath(star(12f, 11.6f, 4.6f, 1.9f, 4), Color(0xFFFFF6C8))
        }
        Ico.STAR -> {
            drawPath(star(12f, 13f, 11f, 4.8f), Color(0xFFB86E00))
            drawPath(star(12f, 12.2f, 10.6f, 4.6f), Brush.linearGradient(listOf(Color(0xFFFFF4A6), Color(0xFFFFC83D), Color(0xFFFF9A1F)), Offset(4f, 2f), Offset(18f, 22f)))
            drawPath(star(10.6f, 10.6f, 3.2f, 1.3f), Color(0x99FFFFFF))
        }
        Ico.STAR_EMPTY -> {
            drawPath(star(12f, 12.4f, 10.6f, 4.6f), Color(0x33FFFFFF))
            drawPath(star(12f, 12.4f, 10.6f, 4.6f), Color(0x55FFFFFF), style = Stroke(1.2f))
        }
        Ico.HEART -> {
            drawPath(heartPath, Brush.linearGradient(listOf(Color(0xFFFF8FA6), Color(0xFFFF2E55), Color(0xFFC20F3A)), Offset(4f, 2f), Offset(20f, 22f)))
            drawOval(Color(0x88FFFFFF), Offset(5.5f, 6f), Size(4.4f, 3f))
        }
        Ico.HEART_EMPTY -> {
            drawPath(heartPath, Color(0x2EFFFFFF))
            drawPath(heartPath, Color(0x55FFFFFF), style = Stroke(1.3f))
        }
        Ico.GEAR -> {
            val p = path {
                for (i in 0 until 16) {
                    val r = if (i % 2 == 0) 10.5f else 8.2f
                    val a = i * PI / 8 - PI / 16
                    val a2 = a + PI / 8
                    if (i == 0) moveTo(12f + (r * cos(a)).toFloat(), 12f + (r * sin(a)).toFloat())
                    lineTo(12f + (r * cos(a)).toFloat(), 12f + (r * sin(a)).toFloat())
                    lineTo(12f + (r * cos(a2)).toFloat(), 12f + (r * sin(a2)).toFloat())
                }
                close()
                addOval(Rect(Offset(12f, 12f), 3.6f))
                fillType = PathFillType.EvenOdd
            }
            drawPath(p, tint)
        }
        Ico.LOCK -> {
            drawRoundRect(tint, Offset(4.5f, 10.5f), Size(15f, 11f), CornerRadius(2.6f))
            drawPath(path { moveTo(7.8f, 10.8f); lineTo(7.8f, 7.6f); cubicTo(7.8f, 2.4f, 16.2f, 2.4f, 16.2f, 7.6f); lineTo(16.2f, 10.8f) }, tint, style = Stroke(2.4f))
            drawCircle(Color(0x99000000), 1.6f, Offset(12f, 15.2f))
            drawRect(Color(0x99000000), Offset(11.3f, 15.5f), Size(1.4f, 3f))
        }
        Ico.PLAY -> drawPath(path { moveTo(7f, 4.2f); lineTo(20f, 12f); lineTo(7f, 19.8f); close() }, tint, style = androidx.compose.ui.graphics.drawscope.Fill)
        Ico.MAP -> {
            drawPath(path { moveTo(3f, 6f); lineTo(9f, 3.5f); lineTo(15f, 6f); lineTo(21f, 3.5f); lineTo(21f, 18f); lineTo(15f, 20.5f); lineTo(9f, 18f); lineTo(3f, 20.5f); close() }, tint.copy(alpha = 0.35f))
            drawPath(path { moveTo(3f, 6f); lineTo(9f, 3.5f); lineTo(15f, 6f); lineTo(21f, 3.5f); lineTo(21f, 18f); lineTo(15f, 20.5f); lineTo(9f, 18f); lineTo(3f, 20.5f); close(); moveTo(9f, 3.5f); lineTo(9f, 18f); moveTo(15f, 6f); lineTo(15f, 20.5f) }, tint, style = Stroke(1.9f, join = StrokeJoin.Round))
        }
        Ico.ARCADE -> {
            drawRoundRect(tint, Offset(2f, 7f), Size(20f, 11f), CornerRadius(5.5f))
            drawRect(Color(0xCC000000), Offset(5.2f, 11.6f), Size(5.2f, 1.8f))
            drawRect(Color(0xCC000000), Offset(6.9f, 9.9f), Size(1.8f, 5.2f))
            drawCircle(Color(0xCC000000), 1.2f, Offset(16f, 11f)); drawCircle(Color(0xCC000000), 1.2f, Offset(18.4f, 13.6f))
        }
        Ico.STORE -> {
            drawRoundRect(tint, Offset(3.5f, 8f), Size(17f, 13.5f), CornerRadius(2.5f))
            drawPath(path { moveTo(8f, 10.5f); lineTo(8f, 7f); cubicTo(8f, 2f, 16f, 2f, 16f, 7f); lineTo(16f, 10.5f) }, tint, style = Stroke(2.1f, cap = StrokeCap.Round))
            drawPath(star(12f, 15f, 3f, 1.3f), Color(0xAA000000))
        }
        Ico.TROPHY -> {
            drawPath(path { moveTo(6.5f, 3.5f); lineTo(17.5f, 3.5f); lineTo(17f, 10f); cubicTo(16.5f, 13.5f, 14f, 15f, 12f, 15f); cubicTo(10f, 15f, 7.5f, 13.5f, 7f, 10f); close() }, tint)
            drawPath(path { moveTo(6.8f, 5.5f); cubicTo(2f, 5.5f, 2.5f, 11f, 7.4f, 11f); moveTo(17.2f, 5.5f); cubicTo(22f, 5.5f, 21.5f, 11f, 16.6f, 11f) }, tint, style = Stroke(1.8f))
            drawRect(tint, Offset(10.8f, 14.5f), Size(2.4f, 3.5f)); drawRoundRect(tint, Offset(7.5f, 18f), Size(9f, 3f), CornerRadius(1f))
        }
        Ico.PROFILE -> {
            drawCircle(tint, 4.6f, Offset(12f, 8f))
            drawPath(path { moveTo(3.5f, 21f); cubicTo(3.5f, 15f, 8f, 13.5f, 12f, 13.5f); cubicTo(16f, 13.5f, 20.5f, 15f, 20.5f, 21f); close() }, tint)
        }
        Ico.CLOSE -> drawPath(path { moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f) }, tint, style = Stroke(2.8f, cap = StrokeCap.Round))
        Ico.BACK -> drawPath(path { moveTo(15f, 4.5f); lineTo(7.5f, 12f); lineTo(15f, 19.5f) }, tint, style = Stroke(2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        Ico.MUSIC -> {
            drawPath(path { moveTo(9f, 17f); lineTo(9f, 5f); lineTo(20f, 3f); lineTo(20f, 15f) }, tint, style = Stroke(2.2f, join = StrokeJoin.Round))
            drawOval(tint, Offset(4f, 14.5f), Size(6.5f, 5f)); drawOval(tint, Offset(15f, 12.5f), Size(6.5f, 5f))
        }
        Ico.SOUND -> {
            drawPath(path { moveTo(3f, 9f); lineTo(7f, 9f); lineTo(12f, 4.5f); lineTo(12f, 19.5f); lineTo(7f, 15f); lineTo(3f, 15f); close() }, tint)
            drawPath(path { moveTo(15f, 8.5f); cubicTo(17f, 10.5f, 17f, 13.5f, 15f, 15.5f); moveTo(17.8f, 5.8f); cubicTo(21.5f, 9.5f, 21.5f, 14.5f, 17.8f, 18.2f) }, tint, style = sw)
        }
        Ico.VIBRATE -> {
            drawRoundRect(tint, Offset(7.5f, 3f), Size(9f, 18f), CornerRadius(2.2f))
            drawRoundRect(Color(0x88000000), Offset(9f, 5f), Size(6f, 12f), CornerRadius(1f))
            drawPath(path { moveTo(4.5f, 8f); lineTo(3f, 10f); lineTo(4.5f, 12f); lineTo(3f, 14f); lineTo(4.5f, 16f); moveTo(19.5f, 8f); lineTo(21f, 10f); lineTo(19.5f, 12f); lineTo(21f, 14f); lineTo(19.5f, 16f) }, tint, style = Stroke(1.5f, cap = StrokeCap.Round))
        }
        Ico.SPARKLE -> { drawPath(star(10f, 13f, 8.5f, 2.4f, 4), tint); drawPath(star(18.5f, 5.5f, 4f, 1.2f, 4), tint) }
        Ico.SHIELD -> {
            val p = path { moveTo(12f, 2.5f); lineTo(20f, 5.5f); lineTo(20f, 11.5f); cubicTo(20f, 16.5f, 16.5f, 20f, 12f, 21.8f); cubicTo(7.5f, 20f, 4f, 16.5f, 4f, 11.5f); lineTo(4f, 5.5f); close() }
            drawPath(p, Brush.linearGradient(listOf(tint, tint.copy(alpha = 0.6f)), Offset(4f, 2f), Offset(20f, 22f)))
            drawPath(path { moveTo(12f, 5f); lineTo(12f, 19f) }, Color(0x55FFFFFF), style = Stroke(1.4f))
        }
        Ico.SNOW -> {
            val p = path {
                for (i in 0 until 3) {
                    val a = i * PI / 3
                    val dx = (9 * cos(a)).toFloat(); val dy = (9 * sin(a)).toFloat()
                    moveTo(12f - dx, 12f - dy); lineTo(12f + dx, 12f + dy)
                }
            }
            drawPath(p, tint, style = Stroke(2.2f, cap = StrokeCap.Round))
            drawCircle(tint, 2.2f, Offset(12f, 12f))
        }
        Ico.EYE -> {
            drawPath(path { moveTo(2f, 12f); cubicTo(6f, 5f, 18f, 5f, 22f, 12f); cubicTo(18f, 19f, 6f, 19f, 2f, 12f); close() }, tint)
            drawCircle(Color(0xCC0B1033), 4.2f, Offset(12f, 12f)); drawCircle(tint, 1.8f, Offset(12f, 12f))
        }
        Ico.GIFT -> {
            drawRoundRect(tint, Offset(3.5f, 10f), Size(17f, 11f), CornerRadius(1.6f))
            drawRoundRect(tint, Offset(2.5f, 7f), Size(19f, 4f), CornerRadius(1.2f))
            drawRect(Color(0x77000000), Offset(10.8f, 7f), Size(2.4f, 14f))
            drawPath(path { moveTo(12f, 7f); cubicTo(8f, 1f, 4f, 5f, 8f, 7f); moveTo(12f, 7f); cubicTo(16f, 1f, 20f, 5f, 16f, 7f) }, tint, style = Stroke(1.8f))
        }
        Ico.CALENDAR -> {
            drawRoundRect(tint, Offset(3f, 5f), Size(18f, 16f), CornerRadius(2.5f))
            drawRect(Color(0x66000000), Offset(3f, 9f), Size(18f, 1.6f))
            drawRect(tint, Offset(7f, 2.5f), Size(2f, 4.5f)); drawRect(tint, Offset(15f, 2.5f), Size(2f, 4.5f))
            for (r in 0..1) for (c in 0..2) drawRect(Color(0x88000000), Offset(6.5f + c * 4.2f, 12.5f + r * 3.8f), Size(2.4f, 2.2f))
        }
        Ico.WHEEL -> {
            drawCircle(tint, 10f, Offset(12f, 12f), style = Stroke(2.2f))
            for (i in 0 until 8) { val a = i * PI / 4; drawLine(tint, Offset(12f, 12f), Offset(12f + (9 * cos(a)).toFloat(), 12f + (9 * sin(a)).toFloat()), 1.4f) }
            drawCircle(tint, 2.6f, Offset(12f, 12f))
        }
        Ico.CHEST -> {
            drawPath(path { moveTo(3f, 11f); cubicTo(3f, 4.5f, 21f, 4.5f, 21f, 11f); close() }, Brush.verticalGradient(listOf(Color(0xFFFFD25C), Color(0xFFE08A0A)), 4f, 11f))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFB8611A), Color(0xFF7A3A0A)), 11f, 21f), Offset(3f, 11f), Size(18f, 10f), CornerRadius(1.5f))
            drawRect(Color(0xFFFFD25C), Offset(3f, 10.2f), Size(18f, 1.8f))
            drawRoundRect(Color(0xFFFFF1A8), Offset(10.4f, 9.2f), Size(3.2f, 4.6f), CornerRadius(0.8f))
        }
        Ico.CHECK -> drawPath(path { moveTo(4.5f, 12.5f); lineTo(9.5f, 17.5f); lineTo(19.5f, 6.5f) }, tint, style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        Ico.DOC -> {
            drawPath(path { moveTo(5f, 2.5f); lineTo(14.5f, 2.5f); lineTo(19f, 7f); lineTo(19f, 21.5f); lineTo(5f, 21.5f); close() }, tint)
            for (i in 0..3) drawRect(Color(0x77000000), Offset(8f, 9.5f + i * 3f), Size(if (i == 3) 5f else 8f, 1.4f))
        }
        Ico.PRIVACY -> {
            drawIcon(Ico.SHIELD, tint)
            drawRoundRect(Color(0xAA000000), Offset(8.8f, 11f), Size(6.4f, 5.5f), CornerRadius(1f))
            drawPath(path { moveTo(10.2f, 11.2f); lineTo(10.2f, 9.5f); cubicTo(10.2f, 7f, 13.8f, 7f, 13.8f, 9.5f); lineTo(13.8f, 11.2f) }, Color(0xAA000000), style = Stroke(1.3f))
        }
        Ico.BOLT -> drawPath(path { moveTo(14f, 2f); lineTo(4.5f, 13.5f); lineTo(11f, 13.5f); lineTo(9.5f, 22f); lineTo(19.5f, 9.5f); lineTo(13f, 9.5f); close() }, tint)
        Ico.TARGET -> { drawCircle(tint, 9.5f, Offset(12f, 12f), style = Stroke(2.2f)); drawCircle(tint, 5.5f, Offset(12f, 12f), style = Stroke(2.2f)); drawCircle(tint, 2f, Offset(12f, 12f)) }
        Ico.FLAME -> {
            drawPath(path { moveTo(12f, 2f); cubicTo(14f, 7f, 19.5f, 9f, 19.5f, 14.5f); cubicTo(19.5f, 19f, 16f, 22f, 12f, 22f); cubicTo(8f, 22f, 4.5f, 19f, 4.5f, 14.5f); cubicTo(4.5f, 11f, 7f, 9f, 8f, 6.5f); cubicTo(9f, 9f, 10f, 10f, 11f, 10.5f); cubicTo(10.5f, 7.5f, 10.8f, 4.5f, 12f, 2f); close() },
                Brush.verticalGradient(listOf(Color(0xFFFFE066), Color(0xFFFF8A1F), Color(0xFFFF3B2E)), 2f, 22f))
            drawPath(path { moveTo(12f, 13f); cubicTo(13.5f, 15f, 15.5f, 16f, 15.5f, 18f); cubicTo(15.5f, 20f, 14f, 21f, 12f, 21f); cubicTo(10f, 21f, 8.5f, 20f, 8.5f, 18f); cubicTo(8.5f, 16f, 11f, 15f, 12f, 13f); close() }, Color(0xFFFFF4B0))
        }
        Ico.CROWN -> {
            drawPath(path { moveTo(3f, 18f); lineTo(4.5f, 7f); lineTo(9f, 11.5f); lineTo(12f, 4.5f); lineTo(15f, 11.5f); lineTo(19.5f, 7f); lineTo(21f, 18f); close() },
                Brush.verticalGradient(listOf(Color(0xFFFFF1A8), Color(0xFFFFC83D), Color(0xFFE08A0A)), 4f, 18f))
            drawRoundRect(Color(0xFFE08A0A), Offset(3f, 18.5f), Size(18f, 2.6f), CornerRadius(1f))
        }
        Ico.PAUSE -> { drawRoundRect(tint, Offset(6f, 4.5f), Size(4f, 15f), CornerRadius(1.4f)); drawRoundRect(tint, Offset(14f, 4.5f), Size(4f, 15f), CornerRadius(1.4f)) }
        Ico.RESTART -> {
            drawArc(tint, -60f, 290f, false, Offset(4f, 4f), Size(16f, 16f), style = Stroke(2.6f, cap = StrokeCap.Round))
            drawPath(path { moveTo(16.5f, 2.5f); lineTo(19.5f, 6.5f); lineTo(14.6f, 7.6f); close() }, tint)
        }
        Ico.PLUS -> drawPath(path { moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f) }, tint, style = Stroke(3f, cap = StrokeCap.Round))
        Ico.INFO -> { drawCircle(tint, 10f, Offset(12f, 12f), style = Stroke(2f)); drawRect(tint, Offset(11f, 10.5f), Size(2f, 7f)); drawCircle(tint, 1.3f, Offset(12f, 7.4f)) }
        Ico.CHART -> { listOf(6f to 8f, 11f to 4f, 16f to 11f).forEachIndexed { i, (x, h) -> drawRoundRect(tint, Offset(x - 2f + i * 0.6f, 21f - (20f - h)), Size(4f, 20f - h), CornerRadius(1f)) } }
        Ico.PALETTE -> {
            val p = path { addOval(Rect(Offset(2.5f, 3f), Size(19f, 18f))); addOval(Rect(Offset(13f, 13f), Size(5f, 5f))); fillType = PathFillType.EvenOdd }
            drawPath(p, tint)
            listOf(Color(0xFFFF3B4E) to Offset(7.5f, 9f), Color(0xFF2F7BFF) to Offset(12f, 7f), Color(0xFF2BD66B) to Offset(16.5f, 9f), Color(0xFFFFD234) to Offset(7.5f, 14f))
                .forEach { (c, o) -> drawCircle(c, 1.9f, o) }
        }
        Ico.BRUSH -> {
            drawRoundRect(tint, Offset(4f, 3f), Size(16f, 16f), CornerRadius(4f))
            drawRoundRect(Color(0x55000000), Offset(7f, 6f), Size(10f, 10f), CornerRadius(2.5f))
            drawPath(star(12f, 11f, 3.5f, 1.4f, 4), Color.White)
        }
        Ico.BURST -> {
            for (i in 0 until 8) { val a = i * PI / 4; drawLine(tint, Offset(12f + (4 * cos(a)).toFloat(), 12f + (4 * sin(a)).toFloat()), Offset(12f + (10 * cos(a)).toFloat(), 12f + (10 * sin(a)).toFloat()), 2.2f, StrokeCap.Round) }
            drawCircle(tint, 2.2f, Offset(12f, 12f))
        }
        Ico.GAUGE -> {
            drawArc(tint, 150f, 240f, false, Offset(3f, 4f), Size(18f, 18f), style = Stroke(2.4f, cap = StrokeCap.Round))
            drawLine(tint, Offset(12f, 13f), Offset(16.5f, 8.5f), 2.4f, StrokeCap.Round); drawCircle(tint, 2f, Offset(12f, 13f))
        }
        Ico.HOME -> drawPath(path { moveTo(3f, 11f); lineTo(12f, 3f); lineTo(21f, 11f); lineTo(19f, 11f); lineTo(19f, 21f); lineTo(14.5f, 21f); lineTo(14.5f, 15f); lineTo(9.5f, 15f); lineTo(9.5f, 21f); lineTo(5f, 21f); lineTo(5f, 11f); close() }, tint)
    }
}

private fun Rect(center: Offset, radius: Float) = Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius)
@Suppress("unused") private fun rr(x: Float, y: Float, w: Float, h: Float, r: Float) = RoundRect(x, y, x + w, y + h, CornerRadius(r))
