package com.ngstudio.brainlogic.ui.dialogs

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ngstudio.brainlogic.ads.AdGate
import com.ngstudio.brainlogic.audio.Sound
import com.ngstudio.brainlogic.core.Difficulty
import com.ngstudio.brainlogic.core.LevelForge
import com.ngstudio.brainlogic.core.LevelKind
import com.ngstudio.brainlogic.core.Mode
import com.ngstudio.brainlogic.core.Rewards
import com.ngstudio.brainlogic.data.Save
import com.ngstudio.brainlogic.game.GameRequest
import com.ngstudio.brainlogic.ui.Nav
import com.ngstudio.brainlogic.ui.Screen
import com.ngstudio.brainlogic.ui.components.Body
import com.ngstudio.brainlogic.ui.components.Btn
import com.ngstudio.brainlogic.ui.components.GameButton
import com.ngstudio.brainlogic.ui.components.GlassPanel
import com.ngstudio.brainlogic.ui.components.Ico
import com.ngstudio.brainlogic.ui.components.Mood
import com.ngstudio.brainlogic.ui.components.Nuro
import com.ngstudio.brainlogic.ui.components.Ribbon
import com.ngstudio.brainlogic.ui.components.RoundButton
import com.ngstudio.brainlogic.ui.components.StarRow
import com.ngstudio.brainlogic.ui.components.Title
import com.ngstudio.brainlogic.ui.components.VIcon
import com.ngstudio.brainlogic.ui.components.darken
import com.ngstudio.brainlogic.ui.components.lighten
import com.ngstudio.brainlogic.ui.theme.T
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Dimmed full-screen modal with a springy pop-in. */
@Composable
fun Modal(onDismiss: (() -> Unit)?, content: @Composable BoxScope.() -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, spring(0.62f, Spring.StiffnessMediumLow)) }
    BackHandler { onDismiss?.invoke() }
    Box(
        Modifier.fillMaxSize().background(Color(0xFF02030C).copy(alpha = 0.72f * a.value.coerceIn(0f, 1f)))
            .pointerInput(Unit) { detectTapGestures { onDismiss?.invoke() } },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.padding(horizontal = 22.dp).graphicsLayer { scaleX = 0.85f + 0.15f * a.value; scaleY = scaleX; alpha = a.value.coerceIn(0f, 1f) }
            .pointerInput(Unit) { detectTapGestures { } }, content = content)
    }
}

/** HUD dialog card: accent title, octagon close button, hairline, then the content. */
@Composable
fun DialogCard(title: String, ribbon: Color, onClose: (() -> Unit)?, glow: Color? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = T.c
    GlassPanel(Modifier.fillMaxWidth(), glow = glow ?: ribbon, padding = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Box(Modifier.width(28.dp).height(3.dp).background(ribbon))
                Spacer(Modifier.height(8.dp))
                Text(title, style = T.display(20, Color.White).copy(shadow = androidx.compose.ui.graphics.Shadow(ribbon.copy(alpha = 0.7f), Offset.Zero, 14f)), maxLines = 2)
            }
            if (onClose != null) RoundButton(Ico.CLOSE, onClose, size = 40.dp)
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.stroke))
        Spacer(Modifier.height(16.dp))
        content()
    }
}

private fun modeIcon(m: Mode): Ico = when (m) {
    Mode.NUMBER, Mode.LETTER -> Ico.TARGET
    Mode.GLYPH -> Ico.SPARKLE
    Mode.COLOR -> Ico.PALETTE
    Mode.SUM -> Ico.CHART
    Mode.SHUFFLE -> Ico.RESTART
    Mode.SPIN -> Ico.WHEEL
    Mode.ECHO -> Ico.MUSIC
    Mode.FLASH -> Ico.BURST
    Mode.COUNT -> Ico.GAUGE
}

/** Before a level: modes, difficulty, best stars, tip, boosts, PLAY. */
@Composable
fun LevelStartDialog(level: Int, onClose: () -> Unit) {
    val c = T.c
    val spec = remember(level) { LevelForge.level(level) }
    var heart by remember { mutableStateOf(false) }
    var shield by remember { mutableStateOf(false) }
    Modal(onClose) {
        DialogCard(if (spec.isBoss) (if (spec.kind == LevelKind.GRAND) "GRAND VAULT $level" else "BOSS VAULT $level") else "VAULT $level",
            if (spec.isBoss) c.gold else c.accent, onClose) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { StarRow(Save.starsOf(level), 40.dp, lift = true) }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                spec.modes.take(4).forEach { m ->
                    Column(Modifier.clip(androidx.compose.foundation.shape.CutCornerShape(8.dp)).background(Color(0x55000000)).border(1.dp, c.stroke, androidx.compose.foundation.shape.CutCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        VIcon(modeIcon(m), 26.dp, c.accent)
                        Text(m.title.uppercase(), style = T.label(9, c.text), maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            val tier = Difficulty.tier(spec.difficulty)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                VIcon(Ico.GAUGE, 20.dp, c.textDim)
                Spacer(Modifier.width(6.dp))
                Text("DIFFICULTY  ", style = T.body(13, FontWeight.Bold, c.textDim))
                Text(tier.uppercase(), style = T.display(15, when (tier) { "Easy" -> c.good; "Medium" -> c.accent; "Hard" -> c.gold; else -> c.bad }))
                if (spec.guided) Text("  ·  TRAINING", style = T.display(13, c.good))
            }
            val tip = spec.tip ?: spec.modes.first().howTo
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Top) {
                VIcon(Ico.INFO, 20.dp, c.accent)
                Spacer(Modifier.width(10.dp))
                Body(tip, 14, align = androidx.compose.ui.text.style.TextAlign.Start, modifier = Modifier.weight(1f))
            }
            if (!spec.guided) {
                Spacer(Modifier.height(14.dp))
                Text("BOOSTS", style = T.display(13, c.textDim))
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BoostChip(Ico.HEART, "+1 HEART", Save.powerCount("heart"), heart, Modifier.weight(1f)) { heart = !heart }
                    BoostChip(Ico.SHIELD, "SHIELD", Save.powerCount("shield"), shield, Modifier.weight(1f)) { shield = !shield }
                }
            }
            Spacer(Modifier.height(18.dp))
            GameButton("PLAY", {
                val useHeart = heart && Save.usePower("heart")
                val useShield = shield && Save.usePower("shield")
                onClose()
                Nav.push(Screen.Game(GameRequest.Level(level)))
                pendingBoosts = useHeart to useShield
            }, Modifier.fillMaxWidth(), style = Btn.GREEN, icon = Ico.PLAY, shine = true, height = 64.dp, fontSize = 24)
        }
    }
}

/** Boosts chosen on the level card, picked up by the game screen. */
var pendingBoosts: Pair<Boolean, Boolean> = false to false

@Composable
private fun BoostChip(icon: Ico, label: String, count: Int, on: Boolean, modifier: Modifier, toggle: () -> Unit) {
    val c = T.c
    val enabled = count > 0
    Row(modifier.height(52.dp).clip(CutCornerShape(8.dp))
        .background(if (on) Brush.verticalGradient(listOf(c.good.copy(alpha = 0.45f), c.good.copy(alpha = 0.15f))) else Brush.verticalGradient(listOf(Color(0x66000000), Color(0x44000000))))
        .border(1.5.dp, if (on) c.good else c.stroke, CutCornerShape(8.dp))
        .pointerInput(enabled, on) { detectTapGestures { if (enabled) { Sound.click(); toggle() } } }
        .padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        VIcon(icon, 26.dp, c.accent)
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = T.display(12, if (enabled) c.text else c.textDim))
            Text(if (enabled) "You have $count" else "None left", style = T.body(11, FontWeight.SemiBold, c.textDim))
        }
        if (on) VIcon(Ico.CHECK, 20.dp, c.good)
    }
}

/** Tapping a locked vault. Debug builds offer a simulated rewarded ad that unlocks it. */
@Composable
fun LockedDialog(level: Int, onClose: () -> Unit) {
    val c = T.c
    Modal(onClose) {
        DialogCard("VAULT $level SEALED", c.stroke.lighten(0.2f), onClose) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Box(contentAlignment = Alignment.Center) {
                    Box(Modifier.size(96.dp).clip(CircleShape).background(Brush.radialGradient(listOf(c.accent.copy(alpha = 0.3f), Color.Transparent))))
                    VIcon(Ico.LOCK, 62.dp, c.text)
                }
            }
            Spacer(Modifier.height(10.dp))
            if (AdGate.enabled) {
                Body("Watch a short ad to unlock this vault right now.", 16)
                Spacer(Modifier.height(6.dp))
                Body("Debug build: the ad is simulated.", 12, c.gold)
                Spacer(Modifier.height(18.dp))
                GameButton("WATCH AD", {
                    AdGate.request(AdGate.Placement.UNLOCK_LEVEL) { ok ->
                        if (ok) { Save.unlockByAd(level); Sound.play("sfx_unlock"); onClose(); Nav.levelCard = level }
                    }
                }, Modifier.fillMaxWidth(), style = Btn.GOLD, icon = Ico.PLAY, shine = true)
            } else {
                Body("Clear vault ${Save.nextLevel} to open the next vault.", 16)
            }
            Spacer(Modifier.height(10.dp))
            GameButton("GO TO VAULT ${Save.nextLevel}", { onClose(); Nav.mapFocus++; Nav.levelCard = Save.nextLevel }, Modifier.fillMaxWidth(), style = Btn.DARK, height = 52.dp, fontSize = 17)
        }
    }
}

/** Simulated rewarded ad (debug and QA builds only; never compiled into a release decision path). */
@Composable
fun AdSimOverlay() {
    val req = AdGate.showing ?: return
    val c = T.c
    var left by remember(req) { mutableIntStateOf(5) }
    LaunchedEffect(req) { while (left > 0) { delay(1000); left-- } }
    BackHandler { AdGate.finish(false) }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF070A1E), Color(0xFF120726)))).pointerInput(Unit) { detectTapGestures { } }, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(28.dp)) {
            Text("SIMULATED AD", style = T.display(14, c.gold))
            Text("Debug build only · no network", style = T.body(12, color = c.textDim))
            Spacer(Modifier.height(24.dp))
            Box(contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(150.dp)) {
                    drawCircle(Color(0x33FFFFFF), style = Stroke(10f))
                    drawArc(Brush.sweepGradient(listOf(c.accent, c.accent2, c.accent)), -90f, 360f * (5 - left) / 5f, false, style = Stroke(12f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
                Nuro(96.dp, if (left == 0) Mood.WINK else Mood.HAPPY)
            }
            Spacer(Modifier.height(20.dp))
            Title(req.placement.label.uppercase(), 22)
            Spacer(Modifier.height(24.dp))
            if (left > 0) Text("Reward in $left…", style = T.display(18, c.textDim))
            else GameButton("CLAIM REWARD", { Sound.play("sfx_reward"); AdGate.finish(true) }, Modifier.width(260.dp), style = Btn.GREEN, icon = Ico.GIFT, shine = true)
            Spacer(Modifier.height(16.dp))
            Text("CLOSE", style = T.display(14, c.textDim), modifier = Modifier.pointerInput(Unit) { detectTapGestures { AdGate.finish(false) } }.padding(10.dp))
        }
    }
}

/** 7-day login calendar. */
@Composable
fun DailyRewardDialog(onClose: () -> Unit) {
    val c = T.c
    val today = Save.loginRewardAvailable()
    var claimed by remember { mutableStateOf(false) }
    Modal(onClose) {
        DialogCard("DAILY GIFT", c.accent2, onClose) {
            Body("Come back every day for bigger gifts. Day 7 adds a Shield!", 14)
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in 0..1) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val range = if (row == 0) 0..3 else 4..6
                    for (d in range) {
                        val isToday = d == today
                        val done = (today >= 0 && d < today) || (claimed && isToday) || (today < 0 && d < Save.loginIndex)
                        Column(Modifier.weight(1f).height(if (d == 6) 96.dp else 92.dp).clip(CutCornerShape(7.dp))
                            .background(if (isToday) Brush.verticalGradient(listOf(c.gold.copy(alpha = 0.55f), c.gold.copy(alpha = 0.15f))) else Brush.verticalGradient(listOf(Color(0x55000000), Color(0x33000000))))
                            .border(if (isToday) 2.dp else 1.dp, if (isToday) c.gold else c.stroke, CutCornerShape(7.dp)),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Text("DAY ${d + 1}", style = T.display(11, if (isToday) Color.White else c.textDim))
                            Box(contentAlignment = Alignment.Center) {
                                VIcon(if (d == 6) Ico.CHEST else Ico.COIN, 34.dp)
                                if (done) VIcon(Ico.CHECK, 26.dp, c.good)
                            }
                            Text("${Rewards.dailyLogin[d]}", style = T.display(13, c.gold))
                        }
                    }
                    if (row == 1) Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(18.dp))
            if (today >= 0 && !claimed) GameButton("CLAIM ${Rewards.dailyLogin[today]}", {
                Save.claimLogin(); claimed = true; Sound.play("sfx_coin"); Sound.play("sfx_reward", 0.7f); Sound.haptic(Sound.Buzz.SUCCESS)
            }, Modifier.fillMaxWidth(), style = Btn.GOLD, icon = Ico.COIN, shine = true)
            else GameButton("SEE YOU TOMORROW", onClose, Modifier.fillMaxWidth(), style = Btn.DARK)
        }
    }
}

/** Lucky Spin: one free spin a day (debug builds can earn another with a simulated ad). */
@Composable
fun SpinDialog(onClose: () -> Unit) {
    val c = T.c
    val rot = remember { Animatable(0f) }
    var spinning by remember { mutableStateOf(false) }
    var prize by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val segs = Rewards.spinWheel
    val colors = listOf(c.accent, c.accent2, c.gold, c.good, c.accent.darken(0.2f), c.bad, c.accent2.darken(0.2f), Color(0xFF9B5CFF))
    Modal(if (spinning) null else onClose) {
        DialogCard("LUCKY SPIN", c.gold, if (spinning) null else onClose) {
            Box(Modifier.fillMaxWidth().height(290.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(270.dp).rotate(rot.value)) {
                    val r = size.minDimension / 2
                    val sweep = 360f / segs.size
                    for (i in segs.indices) {
                        drawArc(Brush.radialGradient(listOf(colors[i].lighten(0.25f), colors[i].darken(0.3f)), center, r), -90f + i * sweep - sweep / 2, sweep, true)
                        drawArc(Color.White.copy(alpha = 0.6f), -90f + i * sweep - sweep / 2, sweep, true, style = Stroke(3f))
                    }
                    drawCircle(Color.White.copy(alpha = 0.9f), r, style = Stroke(8f))
                    for (i in 0 until 24) { val a = i * PI / 12; drawCircle(if (i % 2 == 0) c.gold else Color.White, 5f, Offset(center.x + (r - 4) * cos(a).toFloat(), center.y + (r - 4) * sin(a).toFloat())) }
                }
                // Prize labels (upright, not rotated).
                for (i in segs.indices) {
                    val a = Math.toRadians((-90.0 + i * 360.0 / segs.size + rot.value))
                    val p = segs[i]
                    Box(Modifier.offset(x = (cos(a) * 88).dp, y = (sin(a) * 88).dp)) {
                        if (p.startsWith("c:")) Column(horizontalAlignment = Alignment.CenterHorizontally) { VIcon(Ico.COIN, 22.dp); Text(p.substring(2), style = T.display(13, Color.White)) }
                        else VIcon(if (p == "p:peek") Ico.EYE else Ico.SHIELD, 28.dp, Color.White)
                    }
                }
                Box(Modifier.size(60.dp).clip(CircleShape).background(Brush.radialGradient(listOf(c.gold.lighten(0.4f), c.gold.darken(0.3f)))).border(3.dp, Color.White, CircleShape), contentAlignment = Alignment.Center) { VIcon(Ico.STAR, 34.dp) }
                Canvas(Modifier.size(34.dp).align(Alignment.TopCenter)) {
                    val p = androidx.compose.ui.graphics.Path().apply { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height); close() }
                    drawPath(p, Color.White); drawPath(p, c.bad, style = Stroke(4f))
                }
            }
            Spacer(Modifier.height(10.dp))
            val result = prize
            when {
                result != null -> {
                    Title(if (result.startsWith("c:")) "+${result.substring(2)} COINS!" else "+1 ${result.substring(2).uppercase()}!", 24, c.gold)
                    Spacer(Modifier.height(12.dp))
                    if (AdGate.enabled && !Save.spinAvailable()) GameButton("SPIN AGAIN (AD)", {
                        AdGate.request(AdGate.Placement.EXTRA_SPIN) { ok -> if (ok) { Save.spinBonus(); prize = null } }
                    }, Modifier.fillMaxWidth(), style = Btn.PINK, icon = Ico.PLAY, height = 52.dp, fontSize = 17)
                    Spacer(Modifier.height(8.dp))
                    GameButton("COLLECT", onClose, Modifier.fillMaxWidth(), style = Btn.GREEN)
                }
                Save.spinAvailable() -> GameButton("SPIN!", {
                    if (spinning) return@GameButton
                    spinning = true
                    val pick = weightedPick()
                    val target = rot.value - (rot.value % 360f) + 360f * 6 - pick * (360f / segs.size)
                    scope.launch {
                        var last = 0
                        launch { while (spinning) { val seg = ((rot.value % 360f) / (360f / segs.size)).toInt(); if (seg != last) { last = seg; Sound.play("sfx_spin_tick", 0.6f) }; delay(16) } }
                        rot.animateTo(target, tween(4200, easing = CubicBezierEasing(0.1f, 0.7f, 0.1f, 1f)))
                        spinning = false
                        Save.markSpin()
                        val p = segs[pick]
                        if (p.startsWith("c:")) Save.addCoins(p.substring(2).toInt()).also { Save.saveSettings() } else Save.grantPower(p.substring(2))
                        Sound.play("sfx_reward"); Sound.haptic(Sound.Buzz.SUCCESS)
                        prize = p
                    }
                }, Modifier.fillMaxWidth(), style = Btn.GOLD, icon = Ico.WHEEL, shine = !spinning, enabled = !spinning)
                else -> GameButton("NEXT FREE SPIN TOMORROW", onClose, Modifier.fillMaxWidth(), style = Btn.DARK, fontSize = 16)
            }
        }
    }
}

private fun weightedPick(): Int {
    val w = Rewards.spinWeights
    var r = (Math.random() * w.sum()).toInt()
    for (i in w.indices) { r -= w[i]; if (r < 0) return i }
    return 0
}

/** Star chest: every 30 stars. */
@Composable
fun ChestDialog(onClose: () -> Unit) {
    val c = T.c
    var opened by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(Unit) { repeat(3) { shake.animateTo(1f, tween(80)); shake.animateTo(-1f, tween(80)) }; shake.animateTo(0f, tween(80)) }
    Modal(if (opened) onClose else null) {
        DialogCard("STAR CHEST", c.gold, if (opened) onClose else null) {
            Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(170.dp).clip(CircleShape).background(Brush.radialGradient(listOf(c.gold.copy(alpha = if (opened) 0.6f else 0.25f), Color.Transparent))))
                VIcon(Ico.CHEST, 130.dp, modifier = Modifier.graphicsLayer { rotationZ = shake.value * 6f; scaleX = if (opened) 1.1f else 1f; scaleY = scaleX })
            }
            Body("You collected ${Rewards.STARS_PER_CHEST} more stars!", 15)
            Spacer(Modifier.height(16.dp))
            if (!opened) GameButton("OPEN", { Save.openChest(); opened = true; Sound.play("sfx_chest"); Sound.haptic(Sound.Buzz.SUCCESS) },
                Modifier.fillMaxWidth(), style = Btn.GOLD, icon = Ico.GIFT, shine = true)
            else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    VIcon(Ico.COIN, 34.dp); Text("  +${Rewards.CHEST_COINS}", style = T.display(26, c.gold))
                    Spacer(Modifier.width(16.dp)); VIcon(Ico.SPARKLE, 30.dp, c.accent); Text("  +1 BOOST", style = T.display(18, c.accent))
                }
                Spacer(Modifier.height(14.dp))
                GameButton("AWESOME", onClose, Modifier.fillMaxWidth(), style = Btn.GREEN)
            }
        }
    }
}

/** Simple yes/no confirmation (purchases, reset). */
@Composable
fun ConfirmDialog(title: String, text: String, yes: String, color: Color, onYes: () -> Unit, onClose: () -> Unit, icon: Ico? = null) {
    Modal(onClose) {
        DialogCard(title, color, onClose) {
            Body(text, 16)
            Spacer(Modifier.height(20.dp))
            GameButton(yes, { onYes(); onClose() }, Modifier.fillMaxWidth(), style = if (color == T.c.bad) Btn.RED else Btn.GREEN, icon = icon)
        }
    }
}

