package com.ngstudio.brainlogic.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ngstudio.brainlogic.BuildConfig
import com.ngstudio.brainlogic.audio.Music
import com.ngstudio.brainlogic.data.Save
import com.ngstudio.brainlogic.godot.Playfield
import com.ngstudio.brainlogic.ui.Nav
import com.ngstudio.brainlogic.ui.Screen
import com.ngstudio.brainlogic.ui.components.Body
import com.ngstudio.brainlogic.ui.components.Btn
import com.ngstudio.brainlogic.ui.components.GameButton
import com.ngstudio.brainlogic.ui.components.GlassPanel
import com.ngstudio.brainlogic.ui.components.Ico
import com.ngstudio.brainlogic.ui.components.RoundButton
import com.ngstudio.brainlogic.ui.components.SegTabs
import com.ngstudio.brainlogic.ui.components.Title
import com.ngstudio.brainlogic.ui.components.VIcon
import com.ngstudio.brainlogic.ui.components.VToggle
import com.ngstudio.brainlogic.ui.dialogs.ConfirmDialog
import com.ngstudio.brainlogic.ui.theme.T

@Composable
fun SettingsScreen() {
    val c = T.c
    @Suppress("UNUSED_VARIABLE") val rev = Save.rev
    var reset by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c.bgTop.copy(alpha = 0.6f), c.bgBottom.copy(alpha = 0.85f))))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().displayCutoutPadding().navigationBarsPadding()) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Ico.BACK, { Nav.pop() })
                Spacer(Modifier.width(14.dp))
                Title("SETTINGS", 28)
            }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                GlassPanel(Modifier.fillMaxWidth()) {
                    Section("AUDIO")
                    ToggleRow(Ico.MUSIC, "Music", Save.music) { Save.music = it; Save.saveSettings(); if (it) Music.resume() }
                    ToggleRow(Ico.SOUND, "Sound effects", Save.sfx) { Save.sfx = it; Save.saveSettings() }
                    ToggleRow(Ico.VIBRATE, "Vibration", Save.vibration) { Save.vibration = it; Save.saveSettings() }
                }
                GlassPanel(Modifier.fillMaxWidth()) {
                    Section("DISPLAY")
                    ToggleRow(Ico.SPARKLE, "Screen effects (shake, flashes)", Save.effects) { Save.effects = it; Save.saveSettings(); Playfield.settings() }
                    Spacer(Modifier.height(8.dp))
                    Text("Graphics", style = T.body(16, FontWeight.Bold))
                    Spacer(Modifier.height(8.dp))
                    SegTabs(listOf("HIGH QUALITY", "BATTERY SAVER"), if (Save.quality == 1) 0 else 1, { Save.quality = if (it == 0) 1 else 0; Save.saveSettings(); Playfield.settings() })
                }
                GlassPanel(Modifier.fillMaxWidth()) {
                    Section("HELP & LEGAL")
                    LinkRow(Ico.INFO, "How to play") { Save.replayOnboarding(); Nav.reset(Screen.Onboarding) }
                    LinkRow(Ico.DOC, "Terms of Use") { Nav.push(Screen.Legal("terms")) }
                    LinkRow(Ico.PRIVACY, "Privacy Policy") { Nav.push(Screen.Legal("privacy")) }
                }
                GlassPanel(Modifier.fillMaxWidth(), glow = c.bad) {
                    Section("PROGRESS")
                    Body("Resetting deletes your vaults, stars, coins and items on this device. It can't be undone.", 13, align = androidx.compose.ui.text.style.TextAlign.Start)
                    Spacer(Modifier.height(10.dp))
                    GameButton("RESET PROGRESS", { reset = true }, Modifier.fillMaxWidth(), style = Btn.RED, icon = Ico.RESTART, height = 48.dp, fontSize = 15)
                }
                if (BuildConfig.DEBUG_TOOLS) GlassPanel(Modifier.fillMaxWidth(), glow = c.gold) {
                    Section("DEBUG TOOLS (debug build only)")
                    ToggleRow(Ico.BOLT, "Autopilot plays vaults", Save.debugAutopilot) { Save.debugAutopilot = it; Save.saveSettings() }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GameButton("+5000", { Save.debugAddCoins(5000) }, Modifier.weight(1f), style = Btn.GOLD, icon = Ico.COIN, height = 44.dp, fontSize = 14)
                        GameButton("CLEAR 100", { Save.debugClearTo(Save.highestCleared + 100) }, Modifier.weight(1f), style = Btn.DARK, height = 44.dp, fontSize = 14)
                    }
                }
                Column(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Brain Logic: Mind Vault  ·  v${BuildConfig.VERSION_NAME}", style = T.body(13, FontWeight.SemiBold, c.textDim))
                    Text("Made with the Godot Engine (MIT). Fonts: Orbitron, Chakra Petch (SIL OFL).", style = T.body(11, color = c.textDim.copy(alpha = 0.8f)))
                    Text("Works fully offline · no account · no data collected", style = T.body(11, color = c.textDim.copy(alpha = 0.8f)))
                }
            }
        }
    }
    if (reset) ConfirmDialog("RESET EVERYTHING?", "All progress on this device will be deleted. This can't be undone.", "RESET", c.bad,
        onYes = { Save.resetProgress(); Nav.toast = "Progress reset" }, onClose = { reset = false }, icon = Ico.RESTART)
}

@Composable
private fun Section(t: String) {
    Text(t, style = T.display(14, T.c.accent))
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun ToggleRow(icon: Ico, label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        VIcon(icon, 26.dp, T.c.textDim)
        Spacer(Modifier.width(12.dp))
        Text(label, style = T.body(16, FontWeight.Bold), modifier = Modifier.weight(1f))
        VToggle(on, onChange)
    }
}

@Composable
private fun LinkRow(icon: Ico, label: String, onClick: () -> Unit) {
    GameButton(label.uppercase(), onClick, Modifier.fillMaxWidth().padding(vertical = 4.dp), style = Btn.DARK, icon = icon, height = 50.dp, fontSize = 15)
}

