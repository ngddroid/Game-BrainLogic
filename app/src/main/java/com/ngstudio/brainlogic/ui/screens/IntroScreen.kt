package com.ngstudio.brainlogic.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ngstudio.brainlogic.audio.Sound
import com.ngstudio.brainlogic.data.Save
import com.ngstudio.brainlogic.ui.Nav
import com.ngstudio.brainlogic.ui.Screen
import com.ngstudio.brainlogic.ui.components.HudRings
import com.ngstudio.brainlogic.ui.components.MiniBlock
import com.ngstudio.brainlogic.ui.components.SegmentBar
import com.ngstudio.brainlogic.ui.theme.T
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Branded intro after the system splash: four HUD tiles lock around a glowing hub, then the logo lights up. */
@Composable
fun IntroScreen() {
    val c = T.c
    val fly = remember { Animatable(0f) }
    val hub = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    val sweep = remember { Animatable(-0.3f) }
    val load = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { load.animateTo(1f, tween(2200, easing = LinearEasing)) }
        fly.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        Sound.play("sfx_seal")
        Sound.haptic(Sound.Buzz.CLICK)
        launch { hub.animateTo(1f, tween(350)) }
        Sound.play("sfx_level_start", 0.7f)
        title.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        sweep.animateTo(1.3f, tween(800, easing = FastOutSlowInEasing))
        delay(350)
        if (Save.onboarded) Nav.reset(Screen.Home) else Nav.reset(Screen.Onboarding)
    }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c.bgTop, c.bgBottom))), contentAlignment = Alignment.Center) {
        HudRings(Modifier.fillMaxSize())
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.offset(y = (-30).dp)) {
            Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
                val dirs = listOf(Offset(-1f, -1f), Offset(1f, -1f), Offset(-1f, 1f), Offset(1f, 1f))
                for (i in 0 until 4) {
                    val d = dirs[i]
                    MiniBlock(84.dp, c.accent, c.accent, lit = hub.value * if (i == 0) 0.6f else 0.15f, modifier = Modifier.graphicsLayer {
                        val far = 1f - fly.value
                        translationX = d.x * (46.dp.toPx() + far * 220f)
                        translationY = d.y * (46.dp.toPx() + far * 220f)
                        alpha = fly.value
                    })
                }
                Box(Modifier.size(54.dp).graphicsLayer { scaleX = 0.4f + hub.value * 0.6f; scaleY = scaleX; alpha = hub.value }
                    .clip(CircleShape).background(Color(0xFF02060C)), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Brush.radialGradient(listOf(c.accent, c.accent.copy(alpha = 0.1f)))))
                }
            }
            Spacer(Modifier.height(34.dp))
            Box(Modifier.graphicsLayer { alpha = title.value; scaleX = 0.92f + 0.08f * title.value; scaleY = scaleX }
                .drawWithContent {
                    drawContent()
                    val x = size.width * sweep.value
                    drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.6f), Color.Transparent), Offset(x - 120f, 0f), Offset(x, size.height)))
                }) {
                Text("BRAIN LOGIC", modifier = Modifier.padding(horizontal = 12.dp), style = T.display(40, c.accent).copy(shadow = Shadow(c.accent, Offset.Zero, 30f)))
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.graphicsLayer { alpha = title.value }) {
                Box(Modifier.width(36.dp).height(2.dp).background(c.accent))
                Spacer(Modifier.width(14.dp))
                Text("MIND VAULT", style = T.label(15, c.accent).copy(letterSpacing = 7.sp))
                Spacer(Modifier.width(14.dp))
                Box(Modifier.width(36.dp).height(2.dp).background(c.accent))
            }
        }
        Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 56.dp), contentAlignment = Alignment.BottomCenter) {
            SegmentBar(8, (load.value * 8).toInt(), Modifier.width(180.dp), 3.dp)
        }
    }
}

