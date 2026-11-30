package com.ngstudio.brainlogic.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ngstudio.brainlogic.audio.Sound
import com.ngstudio.brainlogic.core.Glyphs
import com.ngstudio.brainlogic.ui.theme.T
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ------------------------------------------------------------------ colour and shape helpers

fun Color.lighten(f: Float) = lerp(this, Color.White, f)
fun Color.darken(f: Float) = lerp(this, Color.Black, f)

/** HUD button shape: top-left and bottom-right corners cut (as in the reference). */
fun hudCut(c: Dp) = CutCornerShape(topStart = c, topEnd = 0.dp, bottomEnd = c, bottomStart = 0.dp)

/** Draws L-shaped corner brackets (top-left and bottom-right) inside the bounds. */
fun DrawScope.cornerBrackets(color: Color, len: Float, inset: Float, width: Float, all: Boolean = false) {
    fun l(x: Float, y: Float, dx: Float, dy: Float) {
        drawLine(color, Offset(x, y), Offset(x + dx * len, y), width, StrokeCap.Square)
        drawLine(color, Offset(x, y), Offset(x, y + dy * len), width, StrokeCap.Square)
    }
    l(inset, inset, 1f, 1f)
    l(size.width - inset, size.height - inset, -1f, -1f)
    if (all) { l(size.width - inset, inset, -1f, 1f); l(inset, size.height - inset, 1f, -1f) }
}

enum class Btn { PRIMARY, GOLD, GREEN, RED, DARK, PINK }

/**
 * HUD button. Filled styles are flat with cut corners and three faint diagonal stripes on the right;
 * DARK, RED and PINK are outlined. Disabled is slate grey, like the reference's "TAP A ZONE".
 */
@Composable
fun GameButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: Btn = Btn.PRIMARY,
    icon: Ico? = null,
    iconTint: Color? = null,
    height: Dp = 56.dp,
    enabled: Boolean = true,
    shine: Boolean = false,
    fontSize: Int = 18,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = T.c
    val filled = style == Btn.PRIMARY || style == Btn.GOLD || style == Btn.GREEN
    val tone = when (style) { Btn.GOLD -> c.gold; Btn.RED -> c.bad; Btn.PINK -> c.accent2; Btn.DARK -> c.stroke.lighten(0.25f); else -> c.accent }
    val fill = if (!enabled) Color(0xFF2A3450) else if (filled) tone else Color(0x66040810)
    val textColor = if (!enabled) Color(0xFF7D88A3) else if (filled) (if (style == Btn.GOLD) Color(0xFF1E1300) else c.onAccent) else if (style == Btn.DARK) c.text else tone
    var pressed by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (pressed) 0.97f else 1f, spring(0.7f, Spring.StiffnessHigh), label = "press")
    val inf = rememberInfiniteTransition(label = "shine")
    val sweep by inf.animateFloat(-0.4f, 1.4f, infiniteRepeatable(tween(2800, easing = LinearEasing), RepeatMode.Restart), label = "sweep")
    val shape = hudCut(height * 0.28f)
    Box(
        modifier
            .height(height)
            .scale(sc)
            .then(if (filled && enabled) Modifier.shadow(14.dp, shape, ambientColor = tone, spotColor = tone) else Modifier)
            .clip(shape)
            .background(fill)
            .then(if (!filled) Modifier.border(1.5.dp, if (enabled) tone else c.stroke, shape) else Modifier)
            .drawWithContent {
                drawContent()
                // diagonal stripes on the right end
                val stripeColor = if (filled) Color.White.copy(alpha = if (enabled) 0.28f else 0.08f) else tone.copy(alpha = 0.25f)
                for (k in 0 until 3) {
                    val x = size.width - size.height * (0.45f + k * 0.32f)
                    drawLine(stripeColor, Offset(x, size.height * 1.05f), Offset(x + size.height * 0.5f, -size.height * 0.05f), size.height * 0.06f)
                }
                if (pressed) drawRect(Color.White.copy(alpha = 0.12f))
                if (shine && enabled && filled) {
                    val x = size.width * sweep
                    drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.35f), Color.Transparent),
                        Offset(x - size.height, 0f), Offset(x + size.height * 0.2f, size.height)))
                }
            }
            .pointerInput(enabled) {
                detectTapGestures(
                    onPress = {
                        if (!enabled) return@detectTapGestures
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { if (enabled) { Sound.click(); Sound.haptic(Sound.Buzz.TICK); onClick() } },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
            if (icon != null) { VIcon(icon, (fontSize * 1.15f).dp, iconTint ?: textColor); if (text.isNotEmpty()) Spacer(Modifier.width(10.dp)) }
            if (text.isNotEmpty()) Text(text, maxLines = 1, style = T.display(fontSize, textColor, FontWeight.ExtraBold).copy(letterSpacing = (fontSize * 0.14f).sp))
            if (trailing != null) { Spacer(Modifier.width(8.dp)); trailing() }
        }
    }
}

/** Octagon icon button (top bars, close buttons). */
@Composable
fun RoundButton(icon: Ico, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 46.dp, tint: Color? = null, badge: Int = 0) {
    val c = T.c
    var pressed by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (pressed) 0.9f else 1f, spring(0.6f, Spring.StiffnessHigh), label = "rb")
    val shape = CutCornerShape(30)
    Box(modifier.size(size).scale(sc)
        .pointerInput(Unit) { detectTapGestures(onPress = { pressed = true; tryAwaitRelease(); pressed = false }, onTap = { Sound.click(); Sound.haptic(Sound.Buzz.TICK); onClick() }) }) {
        Box(Modifier.fillMaxSize().clip(shape).background(Color(0xCC050A14)).border(1.5.dp, c.accent.copy(alpha = 0.75f), shape),
            contentAlignment = Alignment.Center) { VIcon(icon, size * 0.46f, tint ?: c.accent) }
        if (badge > 0) Box(Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp).size(18.dp).clip(CutCornerShape(30)).background(c.bad), contentAlignment = Alignment.Center) {
            Text(badge.coerceAtMost(9).toString(), style = T.display(12, Color.White))
        }
    }
}

/** HUD panel: chamfered dark glass, hairline border and corner brackets in the accent colour. */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    corner: Dp = 14.dp,
    glow: Color? = null,
    padding: Dp = 16.dp,
    brackets: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = T.c
    val tone = glow ?: c.accent
    val shape = CutCornerShape(corner.coerceAtMost(16.dp))
    Column(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(c.panelHi.copy(alpha = 0.92f), c.panel)))
            .border(1.dp, Brush.verticalGradient(listOf(tone.copy(alpha = 0.5f), c.stroke.copy(alpha = 0.6f))), shape)
            .drawWithContent {
                drawContent()
                if (brackets) cornerBrackets(tone, 14.dp.toPx(), 5.dp.toPx(), 2.dp.toPx())
            }
            .padding(padding),
        content = content,
    )
}

/** Coin counter chip with a rolling number. */
@Composable
fun CoinPill(coins: Int, modifier: Modifier = Modifier, onPlus: (() -> Unit)? = null) {
    val c = T.c
    val shown by animateIntAsState(coins, tween(700, easing = FastOutSlowInEasing), label = "coins")
    val shape = hudCut(10.dp)
    Row(
        modifier.height(40.dp).clip(shape).background(Color(0xCC050A14)).border(1.dp, c.gold.copy(alpha = 0.6f), shape)
            .padding(start = 8.dp, end = if (onPlus != null) 4.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VIcon(Ico.COIN, 24.dp)
        Spacer(Modifier.width(8.dp))
        Text("%,d".format(shown), style = T.display(17, c.gold))
        if (onPlus != null) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(30.dp).clip(CutCornerShape(30)).background(c.gold.copy(alpha = 0.18f)).border(1.dp, c.gold, CutCornerShape(30))
                .pointerInput(Unit) { detectTapGestures { Sound.click(); onPlus() } }, contentAlignment = Alignment.Center) { VIcon(Ico.PLUS, 16.dp, c.gold) }
        }
    }
}

@Composable
fun StarRow(stars: Int, size: Dp, modifier: Modifier = Modifier, gap: Dp = 2.dp, lift: Boolean = false) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Bottom) {
        for (i in 0 until 3) {
            val up = if (lift && i == 1) -size * 0.2f else 0.dp
            VIcon(if (i < stars) Ico.STAR else Ico.STAR_EMPTY, if (lift && i == 1) size * 1.15f else size, modifier = Modifier.offset(y = up))
        }
    }
}

/** Thin progress bar (flat, HUD style). */
@Composable
fun Bar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 6.dp, colors: List<Color>? = null) {
    val c = T.c
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(500), label = "bar")
    Box(modifier.height(height).background(c.stroke.copy(alpha = 0.6f))) {
        Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(if (colors != null && colors.size > 1) Brush.horizontalGradient(colors) else Brush.horizontalGradient(listOf(colors?.firstOrNull() ?: c.accent, colors?.firstOrNull() ?: c.accent))))
    }
}

/** Segmented progress bar ("01 / 05" style). */
@Composable
fun SegmentBar(total: Int, filled: Int, modifier: Modifier = Modifier, height: Dp = 4.dp, color: Color? = null) {
    val c = T.c
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 0 until total) Box(Modifier.weight(1f).height(height).background(if (i < filled) (color ?: c.accent) else c.stroke))
    }
}

/** On/off switch with a square knob. */
@Composable
fun VToggle(on: Boolean, onChange: (Boolean) -> Unit) {
    val c = T.c
    val x by animateFloatAsState(if (on) 1f else 0f, spring(0.8f, Spring.StiffnessMedium), label = "tg")
    val shape = CutCornerShape(6.dp)
    Box(Modifier.width(58.dp).height(30.dp).clip(shape)
        .background(if (on) c.accent.copy(alpha = 0.22f) else Color(0x66040810))
        .border(1.5.dp, if (on) c.accent else c.stroke, shape)
        .pointerInput(on) { detectTapGestures { Sound.click(); Sound.haptic(Sound.Buzz.TICK); onChange(!on) } }) {
        Box(Modifier.offset(x = 4.dp + 28.dp * x, y = 4.dp).size(22.dp).clip(CutCornerShape(5.dp)).background(if (on) c.accent else c.textDim))
    }
}

/** Segmented tabs: the selected segment is filled with the accent. */
@Composable
fun SegTabs(items: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = T.c
    val shape = CutCornerShape(8.dp)
    Row(modifier.height(42.dp).clip(shape).background(Color(0x99040810)).border(1.dp, c.stroke, shape).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        items.forEachIndexed { i, s ->
            val sel = i == selected
            Box(Modifier.weight(1f).fillMaxSize().clip(CutCornerShape(6.dp)).background(if (sel) c.accent else Color.Transparent)
                .pointerInput(i) { detectTapGestures { Sound.click(); onSelect(i) } }, contentAlignment = Alignment.Center) {
                Text(s, style = T.label(11, if (sel) c.onAccent else c.textDim), maxLines = 1)
            }
        }
    }
}

/** Dialog / section header: small letter-spaced line label over an Orbitron title (replaces ribbons). */
@Composable
fun Ribbon(text: String, color: Color, modifier: Modifier = Modifier) {
    Row(modifier.height(54.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Box(Modifier.width(22.dp).height(2.dp).background(color))
        Spacer(Modifier.width(10.dp))
        Text(text, maxLines = 1, style = T.display(22, Color.White).copy(shadow = Shadow(color.copy(alpha = 0.8f), Offset.Zero, 16f)))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.width(22.dp).height(2.dp).background(color))
    }
}

/** Small uppercase label with wide tracking. */
@Composable
fun HudLabel(text: String, color: Color? = null, size: Int = 11, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier = modifier, style = T.label(size, color ?: T.c.textDim), maxLines = 1)
}

/** "BEST · FASTEST · RUNS" style stats row with thin dividers. */
@Composable
fun StatsRow(items: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    val c = T.c
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        items.forEachIndexed { i, (label, value) ->
            if (i > 0) Box(Modifier.width(1.dp).height(34.dp).background(c.stroke))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                HudLabel(label, size = 10)
                Spacer(Modifier.height(4.dp))
                Text(value, style = T.display(20, c.text), maxLines = 1)
            }
        }
    }
}

// ------------------------------------------------------------------ glyphs and the mascot

private val glyphPaths = HashMap<Int, Path>()

fun glyphPath(i: Int): Path = glyphPaths.getOrPut(i) {
    PathParser().parsePathString(Glyphs.paths[i]).toPath().apply { fillType = PathFillType.EvenOdd }
}

@Composable
fun GlyphIcon(index: Int, size: Dp, color: Color = Color.White, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val k = this.size.minDimension / 100f
        scale(k, k, pivot = Offset.Zero) { drawPath(glyphPath(index), color) }
    }
}

enum class Mood { HAPPY, WOW, SAD, THINK, WINK }

/**
 * The mascot, redrawn as a HUD "core": a glowing ring with a pulsing centre. The professional redesign uses it
 * sparingly (it no longer has a cartoon face); [mood] only shifts its colour.
 */
@Composable
fun Nuro(size: Dp, mood: Mood = Mood.HAPPY, modifier: Modifier = Modifier) {
    val c = T.c
    val inf = rememberInfiniteTransition(label = "core")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "spin")
    val pulse by inf.animateFloat(0.75f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    val tone = when (mood) { Mood.SAD -> c.bad; Mood.WOW, Mood.WINK -> c.gold; else -> c.accent }
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2
        drawCircle(Brush.radialGradient(listOf(tone.copy(alpha = 0.35f), Color.Transparent)), r)
        drawCircle(Color(0xFF02060C), r * 0.62f)
        drawCircle(tone, r * 0.62f, style = Stroke(r * 0.09f))
        drawArc(tone.copy(alpha = 0.8f), spin, 110f, false, Offset(r * 0.12f, r * 0.12f), Size(r * 1.76f, r * 1.76f), style = Stroke(r * 0.05f, cap = StrokeCap.Square))
        drawArc(tone.copy(alpha = 0.5f), spin + 180f, 70f, false, Offset(r * 0.12f, r * 0.12f), Size(r * 1.76f, r * 1.76f), style = Stroke(r * 0.05f, cap = StrokeCap.Square))
        drawCircle(tone.copy(alpha = 0.9f), r * 0.16f * pulse)
    }
}

/**
 * HUD tile drawn in Compose (onboarding demo, intro, store fallback): chamfered dark glass, accent stroke and
 * corner brackets. [top] tints the stroke when not sealed; [lit] fills it like the reference's active zone.
 */
@Composable
fun MiniBlock(
    size: Dp,
    top: Color,
    bottom: Color,
    modifier: Modifier = Modifier,
    sealed: Boolean = false,
    glow: Color = top,
    lit: Float = 0f,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val shape = CutCornerShape(size * 0.16f)
    val tone = if (sealed) glow else top
    Box(modifier.size(size).clip(shape)
        .background(Brush.verticalGradient(listOf(lerp(Color(0xFF0B1828), tone, 0.08f + lit * 0.35f), lerp(Color(0xFF050B16), tone, lit * 0.25f))))
        .border(1.5.dp, tone.copy(alpha = if (sealed) 0.45f else 0.9f), shape)
        .drawBehind {
            for (k in 0 until (this.size.height / 6f).toInt()) drawLine(tone.copy(alpha = 0.04f), Offset(0f, k * 6f), Offset(this.size.width, k * 6f), 1f)
        }
        .drawWithContent {
            drawContent()
            cornerBrackets(tone.copy(alpha = if (sealed) 0.5f else 1f), this.size.width * 0.22f, this.size.width * 0.1f, 2.dp.toPx())
        }, contentAlignment = Alignment.Center) {
        if (sealed) Text("?", style = T.display((size.value * 0.36f).toInt(), tone.copy(alpha = 0.4f)))
        content()
    }
}

@Composable
fun Title(text: String, size: Int = 26, color: Color? = null, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Center) {
    val c = T.c
    Text(text, modifier = modifier, textAlign = align, style = T.display(size, color ?: c.text).copy(shadow = Shadow(c.accent.copy(alpha = 0.45f), Offset.Zero, 14f)))
}

@Composable
fun Body(text: String, size: Int = 15, color: Color? = null, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Center, weight: FontWeight = FontWeight.Normal) {
    val c = T.c
    Text(text, modifier = modifier, textAlign = align, style = T.body(size, weight, color ?: c.textDim))
}

/** Text with a vertical gradient fill (logo, big numbers). */
fun gradientText(colors: List<Color>, base: TextStyle) = base.copy(brush = Brush.verticalGradient(colors))

/** HUD rings for screens without the Godot backdrop (intro, legal). */
@Composable
fun HudRings(modifier: Modifier = Modifier) {
    val c = T.c
    val inf = rememberInfiniteTransition(label = "rings")
    val a by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "a")
    Canvas(modifier) {
        val ctr = Offset(size.width / 2, size.height * 0.46f)
        val base = size.width
        drawCircle(Brush.radialGradient(listOf(c.accent.copy(alpha = 0.08f), Color.Transparent), ctr, base * 0.7f), base * 0.7f, ctr)
        listOf(0.22f, 0.38f, 0.58f, 0.85f).forEachIndexed { i, f -> drawCircle(c.accent.copy(alpha = 0.16f - i * 0.03f), base * f, ctr, style = Stroke(1.5f)) }
        for (k in 0 until 72) {
            val ang = k * PI / 36
            val r1 = base * 0.58f; val r2 = r1 + if (k % 6 == 0) 14f else 6f
            drawLine(c.accent.copy(alpha = 0.18f), Offset(ctr.x + (r1 * cos(ang)).toFloat(), ctr.y + (r1 * sin(ang)).toFloat()), Offset(ctr.x + (r2 * cos(ang)).toFloat(), ctr.y + (r2 * sin(ang)).toFloat()), 1.5f)
        }
        drawArc(c.accent.copy(alpha = 0.5f), a, 50f, false, Offset(ctr.x - base * 0.38f, ctr.y - base * 0.38f), Size(base * 0.76f, base * 0.76f), style = Stroke(3f))
    }
}
