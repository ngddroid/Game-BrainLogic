package com.ngstudio.brainlogic.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ngstudio.brainlogic.audio.Sound
import com.ngstudio.brainlogic.core.Achievement
import com.ngstudio.brainlogic.core.Achievements
import com.ngstudio.brainlogic.core.Mode
import com.ngstudio.brainlogic.core.Skill
import com.ngstudio.brainlogic.data.Save
import com.ngstudio.brainlogic.ui.Nav
import com.ngstudio.brainlogic.ui.components.Bar
import com.ngstudio.brainlogic.ui.components.Btn
import com.ngstudio.brainlogic.ui.components.GameButton
import com.ngstudio.brainlogic.ui.components.GlassPanel
import com.ngstudio.brainlogic.ui.components.Ico
import com.ngstudio.brainlogic.ui.components.Mood
import com.ngstudio.brainlogic.ui.components.Nuro
import com.ngstudio.brainlogic.ui.components.Title
import com.ngstudio.brainlogic.ui.components.VIcon
import com.ngstudio.brainlogic.ui.theme.T
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun rankFor(level: Int) = when {
    level < 10 -> "Rookie"; level < 50 -> "Lock Picker"; level < 200 -> "Safe Cracker"; level < 1000 -> "Vault Agent"
    level < 3000 -> "Vault Master"; level < 7000 -> "Mind Titan"; else -> "Legend"
}

@Composable
fun ProfileTab() {
    val c = T.c
    @Suppress("UNUSED_VARIABLE") val rev = Save.rev
    val sorted = Achievements.all.sortedWith(compareBy<Achievement>({ if (it.id !in Save.claimed && Save.achieved(it.id)) 0 else if (it.id in Save.claimed) 2 else 1 }, { -Save.progress(it.id) }))
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), contentPadding = PaddingValues(top = 104.dp, bottom = 140.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            GlassPanel(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(86.dp).clip(CircleShape).background(Brush.radialGradient(listOf(c.accent.copy(alpha = 0.4f), Color.Transparent))), contentAlignment = Alignment.Center) { Nuro(80.dp, Mood.WINK) }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(rankFor(Save.highestCleared).uppercase(), style = T.display(24, c.gold))
                        Text("Highest vault ${Save.highestCleared}", style = T.body(14, FontWeight.SemiBold, c.textDim))
                        Row(verticalAlignment = Alignment.CenterVertically) { VIcon(Ico.STAR, 18.dp); Text(" ${Save.totalStars} stars", style = T.display(15, c.text)) }
                    }
                }
            }
        }
        item {
            val avg = if (Save.reactionCount > 0) Save.reactionSum / Save.reactionCount else 0
            val acc = if (Save.hits + Save.misses > 0) (Save.hits * 100 / (Save.hits + Save.misses)) else 0
            val stats = listOf(
                Triple(Ico.TROPHY, "Vaults", "${Save.highestCleared}"), Triple(Ico.CROWN, "Perfect", "${Save.perfects}"),
                Triple(Ico.BOLT, "Best combo", "${Save.bestCombo}"), Triple(Ico.TARGET, "Accuracy", "$acc%"),
                Triple(Ico.GAUGE, "Avg reaction", if (avg > 0) "%.2fs".format(avg / 1000f) else "—"), Triple(Ico.SPARKLE, "Fastest", if (Save.fastestMs > 0) "%.2fs".format(Save.fastestMs / 1000f) else "—"),
                Triple(Ico.FLAME, "Daily streak", "${Save.streakNow()}"), Triple(Ico.COIN, "Blitz best", "%,d".format(Save.blitzBest)),
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                stats.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { (ico, label, v) ->
                            GlassPanel(Modifier.weight(1f), padding = 12.dp, corner = 18.dp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    VIcon(ico, 28.dp, c.accent)
                                    Spacer(Modifier.width(8.dp))
                                    Column { Text(v, style = T.display(19)); Text(label, style = T.body(12, FontWeight.SemiBold, c.textDim)) }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { SkillRadar() }
        item {
            GlassPanel(Modifier.fillMaxWidth()) {
                Text("MODES", style = T.display(18))
                Spacer(Modifier.height(8.dp))
                Mode.byIntro.forEach { m ->
                    val t = Save.modeTrials[m.ordinal]; val h = Save.modeHits[m.ordinal]
                    val open = Save.nextLevel >= m.intro
                    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(m.title, style = T.body(14, FontWeight.Bold, if (open) c.text else c.textDim), modifier = Modifier.width(120.dp))
                        if (open) Bar(if (t > 0) h.toFloat() / t else 0f, Modifier.weight(1f), 10.dp)
                        else Text("Unlocks at vault ${m.intro}", style = T.body(12, color = c.textDim), modifier = Modifier.weight(1f))
                        Text(if (t > 0) " ${h * 100 / t}%" else "  —", style = T.display(13, c.textDim), modifier = Modifier.width(50.dp))
                    }
                }
            }
        }
        item { Row(verticalAlignment = Alignment.CenterVertically) { Title("ACHIEVEMENTS", 22); Spacer(Modifier.weight(1f)); Text("${Save.claimed.size} / ${Achievements.all.size}", style = T.display(15, c.textDim)) } }
        items(sorted, key = { it.id }) { a -> AchievementRow(a) }
    }
}

@Composable
private fun AchievementRow(a: Achievement) {
    val c = T.c
    val done = Save.achieved(a.id)
    val claimed = a.id in Save.claimed
    GlassPanel(Modifier.fillMaxWidth(), glow = if (done && !claimed) c.gold else c.stroke, padding = 12.dp, corner = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(CutCornerShape(7.dp)).background(Brush.verticalGradient(if (done) listOf(c.gold.copy(alpha = 0.6f), c.gold.copy(alpha = 0.2f)) else listOf(Color(0x44000000), Color(0x22000000)))),
                contentAlignment = Alignment.Center) { VIcon(if (done) Ico.TROPHY else Ico.LOCK, 28.dp, if (done) Color.White else c.textDim) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(a.title.uppercase(), style = T.display(14, if (done) c.text else c.textDim))
                Text(a.desc, style = T.body(12, FontWeight.Normal, c.textDim))
                if (!done) { Spacer(Modifier.height(4.dp)); Bar(Save.progress(a.id), Modifier.fillMaxWidth(), 6.dp) }
            }
            Spacer(Modifier.width(8.dp))
            when {
                claimed -> VIcon(Ico.CHECK, 26.dp, c.good)
                done -> GameButton("+${a.coins}", { if (Save.claim(a.id) > 0) { Sound.play("sfx_coin"); Sound.play("sfx_reward", 0.6f); Nav.toast = "${a.title}: +${a.coins} coins" } },
                    Modifier.width(96.dp), style = Btn.GOLD, icon = Ico.COIN, height = 40.dp, fontSize = 14, shine = true)
                else -> Row(verticalAlignment = Alignment.CenterVertically) { VIcon(Ico.COIN, 18.dp); Text(" ${a.coins}", style = T.display(13, c.textDim)) }
            }
        }
    }
}

/** Five skills from per-mode accuracy, speed and streaks. Playful stats only; no health claims. */
@Composable
private fun SkillRadar() {
    val c = T.c
    fun acc(vararg modes: Mode): Float {
        var h = 0; var t = 0
        modes.forEach { h += Save.modeHits[it.ordinal]; t += Save.modeTrials[it.ordinal] }
        return if (t == 0) 0.08f else (h.toFloat() / t).coerceIn(0.08f, 1f)
    }
    val avg = if (Save.reactionCount > 0) Save.reactionSum / Save.reactionCount else 1500
    val values = mapOf(
        Skill.MEMORY to acc(Mode.NUMBER, Mode.LETTER, Mode.ECHO, Mode.FLASH),
        Skill.FOCUS to acc(Mode.GLYPH, Mode.COLOR),
        Skill.SPEED to ((2000f - avg) / 1500f).coerceIn(0.08f, 1f),
        Skill.TRACKING to acc(Mode.SHUFFLE),
        Skill.LOGIC to acc(Mode.SPIN, Mode.SUM),
    )
    GlassPanel(Modifier.fillMaxWidth()) {
        Text("SKILL MAP", style = T.display(18))
        Box(Modifier.fillMaxWidth().height(250.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(200.dp)) {
                val ctr = Offset(size.width / 2, size.height / 2)
                val r = size.minDimension / 2
                fun pt(i: Int, f: Float): Offset { val a = -PI / 2 + i * 2 * PI / 5; return Offset(ctr.x + (r * f * cos(a)).toFloat(), ctr.y + (r * f * sin(a)).toFloat()) }
                for (ring in 1..4) {
                    val p = Path().apply { for (i in 0 until 5) { val q = pt(i, ring / 4f); if (i == 0) moveTo(q.x, q.y) else lineTo(q.x, q.y) }; close() }
                    drawPath(p, c.stroke.copy(alpha = 0.5f), style = Stroke(2f))
                }
                for (i in 0 until 5) drawLine(c.stroke.copy(alpha = 0.4f), ctr, pt(i, 1f), 2f)
                val vs = Skill.entries.map { values.getValue(it) }
                val poly = Path().apply { vs.forEachIndexed { i, v -> val q = pt(i, v); if (i == 0) moveTo(q.x, q.y) else lineTo(q.x, q.y) }; close() }
                drawPath(poly, Brush.radialGradient(listOf(c.accent.copy(alpha = 0.6f), c.accent2.copy(alpha = 0.35f)), ctr, r))
                drawPath(poly, c.accent, style = Stroke(4f))
                vs.forEachIndexed { i, v -> drawCircle(Color.White, 6f, pt(i, v)) }
            }
            Skill.entries.forEachIndexed { i, s ->
                val a = -PI / 2 + i * 2 * PI / 5
                Text(s.title.uppercase(), style = T.display(12, c.textDim), modifier = Modifier.padding(0.dp).align(Alignment.Center)
                    .then(Modifier.padding(start = (if (cos(a) > 0.2) 170 * cos(a) else 0.0).coerceAtLeast(0.0).dp, end = (if (cos(a) < -0.2) -170 * cos(a) else 0.0).dp,
                        top = (if (sin(a) > 0) 230 * sin(a) else 0.0).dp, bottom = (if (sin(a) < 0) -230 * sin(a) else 0.0).dp)))
            }
        }
    }
}
