package com.ngstudio.brainlogic.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.ngstudio.brainlogic.audio.Music
import com.ngstudio.brainlogic.core.Realms
import com.ngstudio.brainlogic.data.Save
import com.ngstudio.brainlogic.godot.Playfield
import com.ngstudio.brainlogic.ui.components.GlassPanel
import com.ngstudio.brainlogic.ui.components.Ico
import com.ngstudio.brainlogic.ui.components.VIcon
import com.ngstudio.brainlogic.ui.dialogs.AdSimOverlay
import com.ngstudio.brainlogic.ui.screens.GameScreen
import com.ngstudio.brainlogic.ui.screens.HomeScreen
import com.ngstudio.brainlogic.ui.screens.IntroScreen
import com.ngstudio.brainlogic.ui.screens.LegalScreen
import com.ngstudio.brainlogic.ui.screens.OnboardingScreen
import com.ngstudio.brainlogic.ui.screens.SettingsScreen
import com.ngstudio.brainlogic.ui.theme.T
import com.ngstudio.brainlogic.ui.theme.VaultTheme
import kotlinx.coroutines.delay

@Composable
fun AppRoot() {
    VaultTheme {
        val screen = Nav.top
        val c = T.c
        // Godot mode and music follow the screen.
        LaunchedEffect(screen::class) {
            when (screen) {
                is Screen.Game -> {}
                is Screen.Legal -> { Playfield.idle(); Music.play(Music.Track.MENU) }
                is Screen.Intro, is Screen.Onboarding -> { Playfield.menu(0, decor = false); Music.play(Music.Track.MENU) }
                is Screen.Home -> Music.play(Music.Track.MENU)
                else -> { Playfield.menu(Realms.forLevel(Save.nextLevel)); Music.play(Music.Track.MENU) }
            }
        }
        Box(Modifier.fillMaxSize()) {
            // Solid backdrop until Godot draws its living one (and always behind opaque screens).
            val living = Playfield.engineUp && !Playfield.failed && screen !is Screen.Legal && screen !is Screen.Intro
            if (!living && screen !is Screen.Game) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c.bgTop, c.bgBottom))))
            }
            AnimatedContent(
                targetState = screen,
                transitionSpec = { (fadeIn(tween(260)) + scaleIn(tween(260), initialScale = 0.98f)) togetherWith fadeOut(tween(200)) },
                contentKey = { it::class.simpleName + (if (it is Screen.Game) "${it.request}#${it.nonce}" else "") },
                label = "screens",
            ) { s ->
                when (s) {
                    Screen.Intro -> IntroScreen()
                    Screen.Onboarding -> OnboardingScreen()
                    Screen.Home -> HomeScreen()
                    is Screen.Game -> GameScreen(s)
                    Screen.Settings -> SettingsScreen()
                    is Screen.Legal -> LegalScreen(s.page)
                }
            }
            AdSimOverlay()
            Toast()
        }
        BackHandler(enabled = screen !is Screen.Home && screen !is Screen.Game && screen !is Screen.Intro && screen !is Screen.Onboarding) { Nav.pop() }
    }
}

/** Small top banner for achievements and notices. */
@Composable
private fun Toast() {
    val msg = Nav.toast
    LaunchedEffect(msg) { if (msg != null) { delay(2600); Nav.toast = null } }
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 12.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedVisibility(msg != null, enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()) {
            GlassPanel(Modifier.padding(horizontal = 24.dp).clip(RoundedCornerShape(20.dp)), glow = T.c.gold, padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VIcon(Ico.TROPHY, 26.dp, T.c.gold)
                    Spacer(Modifier.width(10.dp))
                    Text(msg ?: "", style = T.body(15, androidx.compose.ui.text.font.FontWeight.Bold))
                }
            }
        }
    }
}
