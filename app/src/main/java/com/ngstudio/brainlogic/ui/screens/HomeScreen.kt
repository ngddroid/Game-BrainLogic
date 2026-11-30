package com.ngstudio.brainlogic.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.ngstudio.brainlogic.audio.Sound
import com.ngstudio.brainlogic.data.Save
import com.ngstudio.brainlogic.ui.Nav
import com.ngstudio.brainlogic.ui.Screen
import com.ngstudio.brainlogic.ui.components.CoinPill
import com.ngstudio.brainlogic.ui.components.HudLabel
import androidx.compose.foundation.shape.CutCornerShape
import com.ngstudio.brainlogic.ui.components.Ico
import com.ngstudio.brainlogic.ui.components.Mood
import com.ngstudio.brainlogic.ui.components.Nuro
import com.ngstudio.brainlogic.ui.components.RoundButton
import com.ngstudio.brainlogic.ui.components.VIcon
import com.ngstudio.brainlogic.ui.components.darken
import com.ngstudio.brainlogic.ui.components.lighten
import com.ngstudio.brainlogic.ui.dialogs.ChestDialog
import com.ngstudio.brainlogic.ui.dialogs.DailyRewardDialog
import com.ngstudio.brainlogic.ui.dialogs.LevelStartDialog
import com.ngstudio.brainlogic.ui.dialogs.LockedDialog
import com.ngstudio.brainlogic.ui.theme.T

/** Shared by the home tabs: a star chest is waiting to be opened. */
var chestPending by mutableStateOf(false)
private var loginShownThisRun = false

@Composable
fun HomeScreen() {
    val c = T.c
    @Suppress("UNUSED_VARIABLE") val rev = Save.rev
    var showLogin by remember { mutableStateOf(false) }
    // Floating decor only on the calmer tabs; the map has its own nodes.
    LaunchedEffect(Nav.tab, Save.theme) { com.ngstudio.brainlogic.godot.Playfield.menu(com.ngstudio.brainlogic.core.Realms.forLevel(Save.nextLevel)) }
    LaunchedEffect(Unit) {
        if (!loginShownThisRun && Save.loginRewardAvailable() >= 0 && Save.highestCleared >= 1 && Save.giftShownDay != Save.today()) {
            loginShownThisRun = true; showLogin = true
            Save.giftShownDay = Save.today(); Save.saveSettings()
        }
    }
    Box(Modifier.fillMaxSize()) {
        // Light veil so menus read clearly over the living backdrop.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c.bgTop.copy(alpha = 0.25f), Color.Transparent, c.bgBottom.copy(alpha = 0.45f)))))
        AnimatedContent(Nav.tab, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }, label = "tab", modifier = Modifier.fillMaxSize()) { t ->
            when (t) {
                0 -> MapTab()
                1 -> ArcadeTab()
                2 -> StoreTab()
                else -> ProfileTab()
            }
        }
        TopBar(Modifier.align(Alignment.TopCenter))
        BottomBar(Modifier.align(Alignment.BottomCenter))
    }
    if (Nav.levelCard > 0) LevelStartDialog(Nav.levelCard) { Nav.levelCard = 0 }
    if (Nav.lockedCard > 0) LockedDialog(Nav.lockedCard) { Nav.lockedCard = 0 }
    if (showLogin) DailyRewardDialog { showLogin = false }
    if (chestPending) ChestDialog { chestPending = false }
}

@Composable
private fun TopBar(modifier: Modifier) {
    val c = T.c
    Row(
        modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(c.bgTop.copy(alpha = 0.97f), c.bgTop.copy(alpha = 0.0f))))
            .statusBarsPadding().displayCutoutPadding().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Reference-style status readout on the left.
        Column(Modifier.weight(1f).pointerInput(Unit) { detectTapGestures { Sound.click(); Nav.tab = 3 } }) {
            val streak = Save.streakNow()
            HudLabel(if (streak > 0) "Daily streak" else "Brain Logic")
            Text(if (streak > 0) "$streak DAY${if (streak == 1) "" else "S"}" else "MIND VAULT", style = T.display(16), maxLines = 1)
        }
        CoinPill(Save.coins, onPlus = { Nav.tab = 2 })
        Spacer(Modifier.width(10.dp))
        RoundButton(Ico.GEAR, { Nav.push(Screen.Settings) }, size = 42.dp)
    }
}

private data class Tab(val icon: Ico, val label: String)
private val tabs = listOf(Tab(Ico.MAP, "VAULTS"), Tab(Ico.ARCADE, "ARCADE"), Tab(Ico.STORE, "STORE"), Tab(Ico.TROPHY, "PROFILE"))

@Composable
private fun BottomBar(modifier: Modifier) {
    val c = T.c
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().align(Alignment.BottomCenter)
                .background(Color(0xF2030610))
                .drawBehind { drawLine(c.stroke, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
                .navigationBarsPadding().height(70.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabItem(0, Modifier.weight(1f)); TabItem(1, Modifier.weight(1f))
            Spacer(Modifier.width(88.dp))
            TabItem(2, Modifier.weight(1f)); TabItem(3, Modifier.weight(1f), badge = Save.claimableCount)
        }
        PlayButton(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 18.dp))
    }
}

@Composable
private fun TabItem(i: Int, modifier: Modifier, badge: Int = 0) {
    val c = T.c
    val sel = Nav.tab == i
    val line by animateFloatAsState(if (sel) 1f else 0f, label = "line")
    Column(modifier.fillMaxSize().pointerInput(i) { detectTapGestures { Sound.click(); Sound.haptic(Sound.Buzz.TICK); Nav.tab = i } },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.width((28 * line).dp).height(2.dp).background(c.accent))
        Spacer(Modifier.height(8.dp))
        Box(contentAlignment = Alignment.Center) {
            VIcon(tabs[i].icon, 24.dp, if (sel) c.accent else c.textDim)
            if (badge > 0) Box(Modifier.align(Alignment.TopEnd).offset(10.dp, (-4).dp).size(16.dp).clip(CutCornerShape(30)).background(c.bad), contentAlignment = Alignment.Center) {
                Text(badge.coerceAtMost(9).toString(), style = T.display(11, Color.White))
            }
        }
        Spacer(Modifier.height(4.dp))
        HudLabel(tabs[i].label, if (sel) c.accent else c.textDim, 9)
    }
}

@Composable
private fun PlayButton(modifier: Modifier) {
    val c = T.c
    val inf = rememberInfiniteTransition(label = "play")
    val pulse by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    var pressed by remember { mutableStateOf(false) }
    val oct = CutCornerShape(30)
    Box(modifier.size(78.dp).pointerInput(Unit) {
        detectTapGestures(onPress = { pressed = true; tryAwaitRelease(); pressed = false },
            onTap = { Sound.click(); Sound.haptic(Sound.Buzz.CLICK); Nav.tab = 0; Nav.mapFocus++; Nav.levelCard = Save.nextLevel })
    }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(78.dp).graphicsLayer { scaleX = 1f + pulse * 0.06f; scaleY = scaleX; alpha = 0.55f - pulse * 0.35f }
            .clip(oct).border(2.dp, c.accent, oct))
        Box(Modifier.size(64.dp).graphicsLayer { scaleX = if (pressed) 0.93f else 1f; scaleY = scaleX }
            .shadow(16.dp, oct, spotColor = c.accent, ambientColor = c.accent).clip(oct).background(c.accent),
            contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                VIcon(Ico.PLAY, 24.dp, c.onAccent)
                Text("PLAY", style = T.label(9, c.onAccent))
            }
        }
    }
}
