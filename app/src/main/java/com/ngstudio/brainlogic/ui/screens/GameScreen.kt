package com.ngstudio.brainlogic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ngstudio.brainlogic.ads.AdGate
import com.ngstudio.brainlogic.audio.Music
import com.ngstudio.brainlogic.audio.Sound
import com.ngstudio.brainlogic.core.Difficulty
import com.ngstudio.brainlogic.core.Rewards
import com.ngstudio.brainlogic.data.Save
import com.ngstudio.brainlogic.game.GameRequest
import com.ngstudio.brainlogic.game.GameSession
import com.ngstudio.brainlogic.game.Outcome
import com.ngstudio.brainlogic.godot.Playfield
import com.ngstudio.brainlogic.ui.Nav
import com.ngstudio.brainlogic.ui.Screen
import com.ngstudio.brainlogic.ui.components.Bar
import com.ngstudio.brainlogic.ui.components.Body
import com.ngstudio.brainlogic.ui.components.Btn
import com.ngstudio.brainlogic.ui.components.GameButton
import com.ngstudio.brainlogic.ui.components.GlassPanel
import com.ngstudio.brainlogic.ui.components.Ico
import com.ngstudio.brainlogic.ui.components.Mood
import com.ngstudio.brainlogic.ui.components.Nuro
import com.ngstudio.brainlogic.ui.components.RoundButton
import com.ngstudio.brainlogic.ui.components.StarRow
import com.ngstudio.brainlogic.ui.components.Title
import com.ngstudio.brainlogic.ui.components.VIcon
import com.ngstudio.brainlogic.ui.components.VToggle
import com.ngstudio.brainlogic.ui.dialogs.DialogCard
import com.ngstudio.brainlogic.ui.dialogs.Modal
import com.ngstudio.brainlogic.ui.dialogs.pendingBoosts
import com.ngstudio.brainlogic.ui.theme.T
import kotlinx.coroutines.delay

@Composable
fun GameScreen(screen: Screen.Game) {
    val c = T.c
    val request = screen.request
    val session = remember(screen.nonce) {
        val (heart, shield) = pendingBoosts
        pendingBoosts = false to false
        GameSession(request, heart, shield)
    }
    val claimableBefore = remember(screen.nonce) { Save.claimableCount }
    var topPx by remember { mutableIntStateOf(0) }
    var bottomPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val screenW = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    DisposableEffect(session) {
        Playfield.session = session
        Music.play(if (session.isBoss) Music.Track.BOSS else Music.Track.GAME)
        Music.duck(false)
        onDispose {
            // A retry / next vault may already own the board; only the current owner clears it.
            if (Playfield.session === session) Playfield.session = null
            Playfield.end(session.token)
        }
    }
    LaunchedEffect(topPx, bottomPx, Playfield.engineUp) {
        if (topPx > 0 && bottomPx > 0) Playfield.game(session.token, session.spec.realm, topPx, bottomPx, (screenW - with(density) { 56.dp.toPx() }).toInt(), topPx / 2)
    }
    LaunchedEffect(session.outcome) {
        if (session.outcome != null && Save.claimableCount > claimableBefore) Nav.toast = "Achievement unlocked! Claim it in your profile."
    }
    BackHandler { if (session.outcome == null) session.pauseGame(!session.paused) }

    val hud = session.hud
    Box(Modifier.fillMaxSize()) {
        if (!Playfield.engineUp || Playfield.failed) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c.bgTop, c.bgBottom))), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                Nuro(110.dp, if (Playfield.failed) Mood.SAD else Mood.THINK)
                Spacer(Modifier.height(12.dp))
                if (Playfield.failed) {
                    Title("GRAPHICS UNAVAILABLE", 20)
                    Spacer(Modifier.height(8.dp))
                    Body("This device couldn't start the game's graphics engine (OpenGL ES 3 is required). Please restart the app.", 15)
                    Spacer(Modifier.height(16.dp))
                    GameButton("BACK", { Nav.pop() }, Modifier.width(200.dp), style = Btn.DARK, icon = Ico.BACK)
                } else Title("OPENING THE VAULT…", 20)
            }
        }
        // ------------------------------------------------ top HUD
        Column(
            Modifier.fillMaxWidth()
                // Measure the whole HUD (insets and padding included) so the board starts below it.
                .onGloballyPositioned { topPx = (it.positionInRoot().y + it.size.height).toInt() + with(density) { 6.dp.roundToPx() } }
                .background(Brush.verticalGradient(listOf(Color(0xE6050712), Color(0x99050712), Color.Transparent)))
                .statusBarsPadding().displayCutoutPadding().padding(horizontal = 14.dp).padding(top = 8.dp, bottom = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Ico.PAUSE, { session.pauseGame(true) }, size = 46.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(session.title, style = T.display(20).copy(shadow = Shadow(c.accent.copy(alpha = 0.7f), Offset.Zero, 14f)))
                    val sub = when {
                        request is GameRequest.Blitz -> "STAGE ${hud.phase + 1} / ${hud.phases}"
                        hud.phases > 1 -> "RING ${hud.phase + 1} / ${hud.phases}"
                        else -> Difficulty.tier(session.spec.difficulty).uppercase()
                    }
                    Text(sub, style = T.display(12, if (session.isBoss) c.gold else c.textDim))
                }
                val shown by animateIntAsState(hud.score, tween(400), label = "score")
                Column(horizontalAlignment = Alignment.End) {
                    Text("SCORE", style = T.display(11, c.textDim))
                    Text("%,d".format(shown), style = T.display(24, Color.White).copy(shadow = Shadow(c.gold.copy(alpha = 0.6f), Offset.Zero, 12f)))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (session.spec.guided) {
                    Box(Modifier.clip(CutCornerShape(6.dp)).background(c.good.copy(alpha = 0.25f)).border(1.dp, c.good, CutCornerShape(6.dp)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                        Text(if (session.isPractice) "PRACTICE · NO TIMER" else "TRAINING · NO HEARTS LOST", style = T.display(11, c.good))
                    }
                } else Hearts(hud.lives, hud.maxLives, hud.shield)
                Spacer(Modifier.weight(1f))
                ComboBadge(hud.combo, hud.multiplier)
            }
            Spacer(Modifier.height(8.dp))
            Bar(if (hud.total > 0) hud.done.toFloat() / hud.total else 0f, Modifier.fillMaxWidth(), 6.dp, listOf(c.accent, c.gold))
        }
        // ------------------------------------------------ bottom HUD
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .onGloballyPositioned { bottomPx = it.size.height }
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99050712), Color(0xE6050712))))
            .navigationBarsPadding().padding(horizontal = 18.dp, vertical = 14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                PowerButton(Ico.EYE, "PEEK", "peek", c.accent, hud.pointMode && !session.spec.guided || (session.spec.guided && hud.pointMode), session)
                PowerButton(Ico.SNOW, "FREEZE", "freeze", Color(0xFFBFF4FF), hud.timed && !hud.frozen && !session.spec.softTimer, session)
                PowerButton(Ico.SHIELD, "SHIELD", "shield", Color(0xFF9BE8FF), !hud.shield && !session.spec.guided, session)
            }
        }
        // READY: seal early during memorise (small bonus).
        AnimatedVisibility(hud.memorizing && session.outcome == null, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = with(density) { bottomPx.toDp() } + 6.dp),
            enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
            GameButton("READY!", { session.goEarly(); Sound.haptic(Sound.Buzz.CLICK) }, Modifier.width(200.dp), style = Btn.GREEN, icon = Ico.CHECK, height = 52.dp, fontSize = 19, shine = true)
        }
        TipBubble(session, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = with(density) { bottomPx.toDp() } + 70.dp))
    }
    if (session.paused && session.outcome == null) PauseDialog(session, screen)
    session.outcome?.let { ResultDialog(session, it, screen) }
}

@Composable
private fun Hearts(lives: Int, max: Int, shield: Boolean) {
    val c = T.c
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (i in 0 until max.coerceAtMost(6)) {
            val on = i < lives
            val sc by animateFloatAsState(if (on) 1f else 0.8f, spring(0.4f, Spring.StiffnessMedium), label = "h$i")
            VIcon(if (on) Ico.HEART else Ico.HEART_EMPTY, 30.dp, modifier = Modifier.graphicsLayer { scaleX = sc; scaleY = sc })
            Spacer(Modifier.width(2.dp))
        }
        if (shield) { Spacer(Modifier.width(6.dp)); VIcon(Ico.SHIELD, 28.dp, Color(0xFF9BE8FF)) }
        if (lives == 1 && max > 1) Text("  LAST HEART!", style = T.display(11, c.bad))
    }
}

@Composable
private fun ComboBadge(combo: Int, mult: Int) {
    val c = T.c
    val col = listOf(Color.White, Color(0xFF7DF2FF), Color(0xFF5CFF9D), Color(0xFFFFD234), Color(0xFFFF7AF5))[(mult - 1).coerceIn(0, 4)]
    val pop = remember { Animatable(1f) }
    LaunchedEffect(combo) { if (combo > 0) { pop.snapTo(1.25f); pop.animateTo(1f, spring(0.35f, Spring.StiffnessMedium)) } }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.alpha(if (combo > 0) 1f else 0.45f)) {
        Column(horizontalAlignment = Alignment.End) {
            Text("COMBO $combo", style = T.display(12, c.textDim))
            Bar(((combo % 5) / 5f).let { if (mult >= 5) 1f else it }, Modifier.width(90.dp), 6.dp, listOf(col, col.copy(alpha = 0.6f)))
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(44.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }.clip(CutCornerShape(30))
            .background(Brush.radialGradient(listOf(col.copy(alpha = 0.55f), Color(0xAA060918)))).border(2.dp, col, CutCornerShape(30)), contentAlignment = Alignment.Center) {
            Text("×$mult", style = T.display(17, Color.White))
        }
    }
}

@Composable
private fun PowerButton(icon: Ico, label: String, id: String, color: Color, usable: Boolean, session: GameSession) {
    val c = T.c
    @Suppress("UNUSED_VARIABLE") val rev = Save.rev
    val count = Save.powerCount(id)
    val enabled = usable && count > 0 && session.outcome == null
    var pressed by remember { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(if (enabled) 1f else 0.4f)
        .pointerInput(enabled) {
            detectTapGestures(onPress = { pressed = true; tryAwaitRelease(); pressed = false }, onTap = {
                if (enabled && session.usePower(id)) { Sound.haptic(Sound.Buzz.CLICK) } else Sound.play("sfx_miss", 0.4f)
            })
        }) {
        Box(Modifier.size(62.dp).graphicsLayer { scaleX = if (pressed) 0.9f else 1f; scaleY = scaleX }) {
            Box(Modifier.fillMaxSize().clip(CutCornerShape(30)).background(Brush.verticalGradient(listOf(c.panelHi, Color(0xFF070A1E))))
                .border(2.dp, Brush.verticalGradient(listOf(color, color.copy(alpha = 0.3f))), CutCornerShape(30)), contentAlignment = Alignment.Center) { VIcon(icon, 32.dp, color) }
            Box(Modifier.align(Alignment.TopEnd).offset(4.dp, (-2).dp).size(22.dp).clip(CutCornerShape(30)).background(if (count > 0) c.gold else c.stroke), contentAlignment = Alignment.Center) {
                Text("$count", style = T.display(12, Color(0xFF3A1E00)))
            }
        }
        Text(label, style = T.display(11, c.textDim), modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun TipBubble(session: GameSession, modifier: Modifier) {
    val tip = session.spec.tip
    val req = session.request
    val fresh = when (req) { is GameRequest.Level -> !Save.cleared(req.n); else -> true }
    var show by remember { mutableStateOf(tip != null && fresh) }
    LaunchedEffect(Unit) { delay(if (session.spec.guided) 9000 else 6500); show = false }
    AnimatedVisibility(show && session.outcome == null, modifier, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
        GlassPanel(Modifier.padding(horizontal = 16.dp).fillMaxWidth().pointerInput(Unit) { detectTapGestures { show = false } }, corner = 10.dp, padding = 12.dp) {
            Row(verticalAlignment = Alignment.Top) {
                VIcon(Ico.INFO, 18.dp, T.c.accent)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("TIP", style = T.label(10, T.c.accent))
                    Text(tip ?: "", style = T.body(14, FontWeight.SemiBold))
                }
            }
        }
    }
}

@Composable
private fun PauseDialog(session: GameSession, screen: Screen.Game) {
    val c = T.c
    Modal({ session.pauseGame(false) }) {
        DialogCard("PAUSED", c.accent, { session.pauseGame(false) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VIcon(Ico.MUSIC, 24.dp, c.textDim); Text("  Music", style = T.body(16, FontWeight.Bold), modifier = Modifier.weight(1f))
                VToggle(Save.music) { Save.music = it; Save.saveSettings() }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                VIcon(Ico.SOUND, 24.dp, c.textDim); Text("  Sound effects", style = T.body(16, FontWeight.Bold), modifier = Modifier.weight(1f))
                VToggle(Save.sfx) { Save.sfx = it; Save.saveSettings() }
            }
            Spacer(Modifier.height(18.dp))
            GameButton("RESUME", { session.pauseGame(false) }, Modifier.fillMaxWidth(), style = Btn.GREEN, icon = Ico.PLAY, shine = true)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GameButton("RESTART", { Nav.replace(Screen.Game(screen.request)) }, Modifier.weight(1f), style = Btn.DARK, icon = Ico.RESTART, height = 50.dp, fontSize = 15)
                GameButton("MAP", { Nav.pop() }, Modifier.weight(1f), style = Btn.DARK, icon = Ico.MAP, height = 50.dp, fontSize = 15)
            }
        }
    }
}

@Composable
private fun ResultDialog(session: GameSession, o: Outcome, screen: Screen.Game) {
    val c = T.c
    val req = session.request
    var doubled by remember { mutableStateOf(false) }
    var shownStars by remember { mutableIntStateOf(0) }
    LaunchedEffect(o) {
        if (o.won) for (i in 1..o.stars) { delay(380); shownStars = i; Sound.play("sfx_star_$i"); Sound.haptic(Sound.Buzz.CLICK) }
        if (o.coins > 0) { delay(250); Sound.play("sfx_coin") }
        if (o.chest) chestPending = true
    }
    val title = when {
        req is GameRequest.Blitz -> "BLITZ OVER"
        req is GameRequest.Practice -> if (o.won) "PRACTICE DONE" else "KEEP PRACTISING"
        o.won && req is GameRequest.Daily -> "DAILY CRACKED!"
        o.won -> "VAULT CRACKED!"
        else -> "VAULT LOCKED"
    }
    Modal(null) {
        DialogCard(title, if (o.won || req is GameRequest.Blitz) c.gold else c.bad, null) {
            if (o.won && req !is GameRequest.Blitz) {
                val pop = remember { Animatable(1f) }
                LaunchedEffect(shownStars) { if (shownStars > 0) { pop.snapTo(1.25f); pop.animateTo(1f, spring(0.35f, Spring.StiffnessMedium)) } }
                Row(Modifier.fillMaxWidth().graphicsLayer { scaleX = pop.value; scaleY = pop.value }, horizontalArrangement = Arrangement.Center) { StarRow(shownStars, 64.dp, lift = true, gap = 6.dp) }
                Spacer(Modifier.height(8.dp))
            } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { Nuro(96.dp, if (req is GameRequest.Blitz) Mood.WOW else Mood.SAD) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Stat("SCORE", "%,d".format(o.score))
                Stat("BEST COMBO", "${o.bestCombo}")
                Stat("AVG TAP", if (o.avgReactionMs > 0) "%.2fs".format(o.avgReactionMs / 1000f) else "—")
            }
            if (req is GameRequest.Blitz) { Spacer(Modifier.height(6.dp)); Body("Best: %,d".format(Save.blitzBest), 15, c.gold) }
            if (req is GameRequest.Daily && o.won) { Spacer(Modifier.height(6.dp)); Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) { VIcon(Ico.FLAME, 26.dp); Text(" ${o.streak}-DAY STREAK", style = T.display(17, c.gold)) } }
            if (o.coins > 0) {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth().clip(CutCornerShape(8.dp)).background(Color(0x55000000)).padding(10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    VIcon(Ico.COIN, 34.dp)
                    val coins by animateIntAsState(if (doubled) o.coins * 2 else o.coins, tween(800), label = "c")
                    Text("  +$coins", style = T.display(28, c.gold))
                    if (o.firstClear) Text("   FIRST CLEAR", style = T.display(12, c.good))
                }
                if (AdGate.enabled && !doubled && o.won) {
                    Spacer(Modifier.height(10.dp))
                    GameButton("×2 COINS · WATCH AD", { AdGate.request(AdGate.Placement.DOUBLE_COINS) { ok -> if (ok) { Save.addCoins(o.coins); Save.saveSettings(); doubled = true; Sound.play("sfx_coin") } } },
                        Modifier.fillMaxWidth(), style = Btn.PINK, icon = Ico.PLAY, height = 48.dp, fontSize = 15)
                }
            }
            Spacer(Modifier.height(16.dp))
            if (o.won) {
                if (req is GameRequest.Level && req.n < Difficulty.MAX_LEVEL) {
                    GameButton("NEXT VAULT", { Nav.replace(Screen.Game(GameRequest.Level(req.n + 1))) }, Modifier.fillMaxWidth(), style = Btn.GREEN, icon = Ico.PLAY, shine = true, height = 62.dp, fontSize = 22)
                    Spacer(Modifier.height(10.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GameButton("REPLAY", { Nav.replace(Screen.Game(req)) }, Modifier.weight(1f), style = Btn.DARK, icon = Ico.RESTART, height = 50.dp, fontSize = 15)
                    GameButton("MAP", { Nav.pop() }, Modifier.weight(1f), style = if (req is GameRequest.Level) Btn.DARK else Btn.GREEN, icon = Ico.MAP, height = 50.dp, fontSize = 15)
                }
            } else {
                if (o.canRevive) {
                    GameButton("CONTINUE", {
                        if (Save.spend(Rewards.CONTINUE_COST)) session.revive() else Nav.toast = "Not enough coins"
                    }, Modifier.fillMaxWidth(), style = Btn.GOLD, icon = Ico.HEART, shine = true, height = 60.dp,
                        trailing = { Row(verticalAlignment = Alignment.CenterVertically) { VIcon(Ico.COIN, 22.dp); Text("${Rewards.CONTINUE_COST}", style = T.display(16, Color(0xFF3A1E00))) } })
                    if (AdGate.enabled) {
                        Spacer(Modifier.height(10.dp))
                        GameButton("CONTINUE · WATCH AD", { AdGate.request(AdGate.Placement.CONTINUE) { ok -> if (ok) session.revive() } },
                            Modifier.fillMaxWidth(), style = Btn.PINK, icon = Ico.PLAY, height = 50.dp, fontSize = 16)
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GameButton("RETRY", { Nav.replace(Screen.Game(req)) }, Modifier.weight(1f), style = Btn.PRIMARY, icon = Ico.RESTART, height = 52.dp, fontSize = 16)
                    GameButton("MAP", { Nav.pop() }, Modifier.weight(1f), style = Btn.DARK, icon = Ico.MAP, height = 52.dp, fontSize = 16)
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    val c = T.c
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = T.display(20))
        Text(label, style = T.display(10, c.textDim), textAlign = TextAlign.Center)
    }
}

