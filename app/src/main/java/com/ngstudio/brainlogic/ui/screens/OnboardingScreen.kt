package com.ngstudio.brainlogic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ngstudio.brainlogic.audio.Sound
import com.ngstudio.brainlogic.data.Save
import com.ngstudio.brainlogic.game.GameRequest
import com.ngstudio.brainlogic.ui.Nav
import com.ngstudio.brainlogic.ui.Screen
import com.ngstudio.brainlogic.ui.components.Body
import com.ngstudio.brainlogic.ui.components.Btn
import com.ngstudio.brainlogic.ui.components.GameButton
import com.ngstudio.brainlogic.ui.components.HudLabel
import com.ngstudio.brainlogic.ui.components.MiniBlock
import com.ngstudio.brainlogic.ui.components.SegmentBar
import com.ngstudio.brainlogic.ui.components.Title
import com.ngstudio.brainlogic.ui.theme.T
import kotlinx.coroutines.delay

/**
 * How to play: four pages in the reference layout, BACK and NEXT only (no skip).
 * The last page is a real try: the player must tap the right home block to continue.
 */
@Composable
fun OnboardingScreen() {
    val c = T.c
    var page by remember { mutableIntStateOf(0) }
    var solved by remember { mutableStateOf(false) }
    val replay = remember { Save.highestCleared > 0 }
    BackHandler(page > 0) { page-- }
    val titles = listOf("THESE ARE YOUR\nBLOCKS", "EVERY BLOCK HAS\nA NUMBER", "THE NUMBERS WILL\nBE HIDDEN", "TAP WHERE THE\nNUMBER BELONGS")
    val bodies = listOf(
        "Two on top, two below. Learn where they are.",
        "Top-left 1 · Top-right 2\nBottom-left 3 · Bottom-right 4",
        "The vault seals and the blocks go blank.\nKeep the layout in your head.",
        "A number shows up in any block. Tap the block that number belongs to, not the block it appears in.",
    )
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c.bgTop.copy(alpha = 0.55f), c.bgBottom.copy(alpha = 0.75f))))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().displayCutoutPadding().navigationBarsPadding().padding(horizontal = 22.dp)) {
            Spacer(Modifier.height(16.dp))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                HudLabel("How to play", size = 12)
                Text("%02d / 04".format(page + 1), style = T.display(20, c.accent))
            }
            Spacer(Modifier.height(14.dp))
            SegmentBar(4, page + 1, Modifier.fillMaxWidth(), 4.dp)
            AnimatedContent(page, transitionSpec = { (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut()) },
                label = "page", modifier = Modifier.weight(1f)) { p ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
                    Spacer(Modifier.height(28.dp))
                    Title(titles[p], 26)
                    Spacer(Modifier.height(12.dp))
                    Body(if (p == 3 && solved) "That's it! Every vault works like this, with a few new tricks along the way." else bodies[p], 16)
                    Spacer(Modifier.weight(1f))
                    when (p) {
                        0 -> DemoBoard(state = 0)
                        1 -> DemoBoard(state = 1)
                        2 -> DemoBoard(state = 2)
                        else -> TryBoard(onSolved = { solved = true })
                    }
                    Spacer(Modifier.weight(1f))
                }
            }
            val last = page == 3
            Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (page > 0) GameButton("BACK", { page-- }, Modifier.weight(0.42f), style = Btn.DARK)
                GameButton(
                    text = if (!last) "NEXT" else if (!solved) "TAP A BLOCK" else if (replay) "DONE" else "START VAULT 1",
                    onClick = {
                        if (!last) page++
                        else if (solved) {
                            Save.completeOnboarding()
                            Nav.reset(Screen.Home)
                            if (!replay) Nav.push(Screen.Game(GameRequest.Level(1)))
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !last || solved,
                    shine = last && solved,
                )
            }
        }
    }
}

private val TILE: Dp = 132.dp
private val GAP: Dp = 14.dp

/** 2 × 2 board of HUD tiles with a hub ring in the middle (as in the reference). */
@Composable
private fun Board(hub: String, tile: @Composable (i: Int) -> Unit) {
    val c = T.c
    Box(contentAlignment = Alignment.Center) {
        Column(verticalArrangement = Arrangement.spacedBy(GAP)) {
            for (r in 0..1) Row(horizontalArrangement = Arrangement.spacedBy(GAP)) { for (k in 0..1) tile(r * 2 + k) }
        }
        Box(Modifier.size(66.dp).clip(CircleShape).background(Color(0xFF02060C)).border(4.dp, c.accent, CircleShape), contentAlignment = Alignment.Center) {
            Text(hub, style = T.display(14, Color.White))
        }
    }
}

@Composable
private fun Num(n: String, size: Int = 46, color: Color = Color.White) {
    val c = T.c
    Text(n, style = T.display(size, color).copy(shadow = Shadow(c.accent.copy(alpha = 0.8f), Offset.Zero, 18f)))
}

/** Pages 1–3: the board fades in, gets its numbers, then seals. */
@Composable
private fun DemoBoard(state: Int) {
    val c = T.c
    val pops = remember { List(4) { Animatable(if (state == 0) 0f else 1f) } }
    LaunchedEffect(state) {
        if (state == 0) pops.forEachIndexed { i, a -> delay(110); Sound.play("sfx_seal", 0.35f); a.animateTo(1f, tween(260, easing = FastOutSlowInEasing)) }
    }
    val inf = rememberInfiniteTransition(label = "demo")
    val hl by inf.animateFloat(0f, 4f, infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart), label = "hl")
    Board(hub = when (state) { 0 -> ""; 1 -> "${hl.toInt() % 4 + 1}/4"; else -> "?" }) { i ->
        val lit = if (state == 1 && hl.toInt() % 4 == i) 0.55f else 0f
        MiniBlock(TILE, c.accent, c.accent, sealed = state == 2, glow = c.accent, lit = lit,
            modifier = Modifier.graphicsLayer { alpha = pops[i].value; scaleX = 0.9f + 0.1f * pops[i].value; scaleY = scaleX }) {
            when (state) {
                0 -> HudLabel("B${i + 1}", c.accent, 10, Modifier.align(if (i % 2 == 0) Alignment.TopStart else Alignment.TopEnd).padding(14.dp))
                1 -> {
                    HudLabel(listOf("Top-left", "Top-right", "Bottom-left", "Bottom-right")[i], c.accent, 8,
                        Modifier.align(Alignment.TopCenter).padding(top = 12.dp))
                    Num("${i + 1}")
                }
                else -> {}
            }
        }
    }
}

/** Page 4: the cue "3" appears in the top-left block; its home is bottom-left. */
@Composable
private fun TryBoard(onSolved: () -> Unit) {
    val c = T.c
    var done by remember { mutableStateOf(false) }
    var wrong by remember { mutableIntStateOf(-1) }
    var hint by remember { mutableStateOf(false) }
    val cue = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(350); Sound.play("sfx_cue"); cue.animateTo(1f, tween(260)) }
    LaunchedEffect(wrong) { if (wrong >= 0) { delay(450); wrong = -1 } }
    val inf = rememberInfiniteTransition(label = "try")
    val pulse by inf.animateFloat(0f, 0.6f, infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "p")
    Board(hub = if (done) "OK" else "TAP") { i ->
        val isHome = i == 2
        val lit = if (done && isHome) 0.6f else if (hint && isHome) pulse else 0f
        val tone = if (wrong == i) c.bad else c.accent
        MiniBlock(TILE, tone, tone, sealed = !(done && isHome) && i != 0, glow = tone, lit = lit,
            modifier = Modifier.pointerInput(done) {
                detectTapGestures {
                    if (done) return@detectTapGestures
                    if (isHome) { done = true; Sound.hitNote(3); Sound.play("sfx_reward", 0.7f); Sound.haptic(Sound.Buzz.SUCCESS); onSolved() }
                    else { wrong = i; hint = true; Sound.play("sfx_miss"); Sound.haptic(Sound.Buzz.HEAVY) }
                }
            }) {
            if (i == 0 && !done) {
                HudLabel("Shows 3", c.accent, 8, Modifier.align(Alignment.TopEnd).padding(12.dp))
                Box(Modifier.graphicsLayer { scaleX = cue.value; scaleY = cue.value }) { Num("3", 50, Color(0xFFE9FDFF)) }
            }
            if (i == 0 && done) Text("?", style = T.display(46, c.accent.copy(alpha = 0.4f)))
            if (isHome && done) { Num("3"); HudLabel("Home", Color.White, 8, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)) }
            if (isHome && hint && !done) HudLabel("Tap here", c.accent, 8, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
        }
    }
}

