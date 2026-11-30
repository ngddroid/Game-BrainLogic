package com.ngstudio.brainlogic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ngstudio.brainlogic.audio.Sound
import com.ngstudio.brainlogic.core.Grid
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
import com.ngstudio.brainlogic.ui.components.Title
import com.ngstudio.brainlogic.ui.components.VIcon
import com.ngstudio.brainlogic.ui.dialogs.DailyRewardDialog
import com.ngstudio.brainlogic.ui.dialogs.SpinDialog
import com.ngstudio.brainlogic.ui.theme.T
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArcadeTab() {
    val c = T.c
    @Suppress("UNUSED_VARIABLE") val rev = Save.rev
    var spin by remember { mutableStateOf(false) }
    var gift by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val untilMidnight = remember(now) { Duration.between(LocalDateTime.now(), LocalDateTime.now().toLocalDate().plusDays(1).atTime(LocalTime.MIDNIGHT)) }
    val timer = "%02d:%02d:%02d".format(untilMidnight.toHours(), untilMidnight.toMinutesPart(), untilMidnight.toSecondsPart())

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 104.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Title("ARCADE", 30)
        // Daily Vault
        GlassPanel(Modifier.fillMaxWidth(), glow = c.accent2) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VIcon(Ico.FLAME, 52.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("DAILY VAULT", style = T.display(22))
                    Text("${Save.streakNow()}-day streak · ${Save.shields} streak shield${if (Save.shields == 1) "" else "s"}", style = T.body(13, FontWeight.SemiBold, c.textDim))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) { VIcon(Ico.COIN, 20.dp); Text(" ${Rewards.dailyVault(Save.streakNow() + 1)}", style = T.display(15, c.gold)) }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val streak = Save.streakNow()
                for (d in 0 until 7) {
                    val filled = d < (streak % 7).let { if (it == 0 && streak > 0) 7 else it }
                    Box(Modifier.size(36.dp).clip(CutCornerShape(30)).background(if (filled) Brush.verticalGradient(listOf(Color(0xFFFFD25C), Color(0xFFFF6A1F))) else Brush.verticalGradient(listOf(Color(0x44000000), Color(0x22000000))))
                        .border(1.5.dp, if (filled) Color(0xFFFFE9A8) else c.stroke, CutCornerShape(30)), contentAlignment = Alignment.Center) {
                        if (filled) VIcon(Ico.CHECK, 18.dp, Color(0xFF3A1200)) else Text("${d + 1}", style = T.display(12, c.textDim))
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            if (Save.dailyDone()) GameButton("NEW VAULT IN $timer", {}, Modifier.fillMaxWidth(), style = Btn.DARK, enabled = false, fontSize = 16)
            else GameButton("PLAY DAILY", { Nav.push(Screen.Game(GameRequest.Daily)) }, Modifier.fillMaxWidth(), style = Btn.PINK, icon = Ico.PLAY, shine = true)
        }
        // Blitz
        GlassPanel(Modifier.fillMaxWidth(), glow = c.gold) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VIcon(Ico.BOLT, 50.dp, c.gold)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("BLITZ", style = T.display(22))
                    Body("Endless cues, a speeding timer and growing boards. How far can you go?", 13, align = TextAlign.Start)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("BEST ", style = T.display(14, c.textDim)); Text("%,d".format(Save.blitzBest), style = T.display(20, c.gold))
                Spacer(Modifier.weight(1f))
                GameButton("PLAY", { Nav.push(Screen.Game(GameRequest.Blitz)) }, Modifier.width(150.dp), style = Btn.GOLD, icon = Ico.BOLT, height = 50.dp, fontSize = 18)
            }
        }
        // Practice
        var mode by remember { mutableStateOf(Mode.NUMBER) }
        var blocks by remember { mutableIntStateOf(4) }
        GlassPanel(Modifier.fillMaxWidth(), glow = c.good) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VIcon(Ico.TARGET, 46.dp, c.good)
                Spacer(Modifier.width(12.dp))
                Column { Text("PRACTICE", style = T.display(22)); Text("No timer, nothing to lose", style = T.body(13, FontWeight.SemiBold, c.textDim)) }
            }
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Mode.byIntro.forEach { m ->
                    val open = Save.nextLevel >= m.intro
                    Chip(if (open) m.title else "${m.title} · L${m.intro}", m == mode, open) { mode = m }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("BOARD", style = T.display(12, c.textDim))
            Spacer(Modifier.height(6.dp))
            val sizes = when (mode) {
                Mode.COLOR -> listOf(4, 6, 8)
                Mode.ECHO -> listOf(4, 6, 9)
                Mode.FLASH, Mode.COUNT -> listOf(9, 12, 16, 20)
                Mode.SUM, Mode.SHUFFLE -> listOf(4, 6, 9, 12)
                else -> listOf(4, 6, 9, 12, 16)
            }
            LaunchedEffect(mode) { if (blocks !in sizes) blocks = sizes.first() }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sizes.forEach { b ->
                    val (cols, rows) = Grid.shape(b)
                    Chip("${cols}×$rows", b == blocks, true, Modifier.weight(1f)) { blocks = b }
                }
            }
            Spacer(Modifier.height(14.dp))
            GameButton("PRACTICE", { Nav.push(Screen.Game(GameRequest.Practice(mode, blocks))) }, Modifier.fillMaxWidth(), style = Btn.GREEN, icon = Ico.PLAY)
        }
        // Rewards row
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RewardCard(Ico.WHEEL, "LUCKY SPIN", if (Save.spinAvailable()) "Free spin ready!" else "Next in $timer", Save.spinAvailable(), Modifier.weight(1f)) { spin = true }
            val gi = Save.loginRewardAvailable()
            RewardCard(Ico.GIFT, "DAILY GIFT", if (gi >= 0) "Day ${gi + 1} gift ready!" else "Next in $timer", gi >= 0, Modifier.weight(1f)) { gift = true }
        }
    }
    if (spin) SpinDialog { spin = false }
    if (gift) DailyRewardDialog { gift = false }
}

@Composable
private fun Chip(text: String, selected: Boolean, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = T.c
    Box(modifier.height(38.dp).clip(CutCornerShape(9.dp))
        .background(if (selected) Brush.verticalGradient(listOf(c.good.copy(alpha = 0.7f), c.good.copy(alpha = 0.3f))) else Brush.verticalGradient(listOf(Color(0x55000000), Color(0x33000000))))
        .border(1.5.dp, if (selected) c.good else c.stroke.copy(alpha = 0.7f), CutCornerShape(9.dp))
        .pointerInput(enabled) { detectTapGestures { if (enabled) { Sound.click(); onClick() } } }
        .padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
        Text(text.uppercase(), style = T.display(12, if (!enabled) c.textDim.copy(alpha = 0.6f) else if (selected) Color.White else c.text), maxLines = 1)
    }
}

@Composable
private fun RewardCard(icon: Ico, title: String, sub: String, ready: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = T.c
    GlassPanel(modifier.pointerInput(Unit) { detectTapGestures { Sound.click(); onClick() } }, glow = if (ready) c.gold else c.stroke, padding = 14.dp) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            VIcon(icon, 54.dp, if (ready) c.gold else c.textDim)
            if (ready) Box(Modifier.align(Alignment.TopEnd).size(14.dp).clip(CutCornerShape(30)).background(c.bad))
        }
        Spacer(Modifier.height(8.dp))
        Text(title, style = T.display(15), modifier = Modifier.align(Alignment.CenterHorizontally))
        Text(sub, style = T.body(12, FontWeight.SemiBold, if (ready) c.good else c.textDim), modifier = Modifier.align(Alignment.CenterHorizontally), maxLines = 1)
    }
}
