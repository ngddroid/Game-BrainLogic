package com.ngstudio.brainlogic.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ngstudio.brainlogic.audio.Sound
import com.ngstudio.brainlogic.core.Difficulty
import com.ngstudio.brainlogic.core.LevelForge
import com.ngstudio.brainlogic.core.Realms
import com.ngstudio.brainlogic.data.Save
import com.ngstudio.brainlogic.ui.Nav
import com.ngstudio.brainlogic.ui.components.GameButton
import com.ngstudio.brainlogic.ui.components.GlassPanel
import com.ngstudio.brainlogic.ui.components.HudLabel
import com.ngstudio.brainlogic.ui.components.Ico
import com.ngstudio.brainlogic.ui.components.SegmentBar
import com.ngstudio.brainlogic.ui.components.StatsRow
import com.ngstudio.brainlogic.ui.components.VIcon
import com.ngstudio.brainlogic.ui.components.cornerBrackets
import com.ngstudio.brainlogic.ui.theme.T

/*
 * The VAULTS map (docs/POLISH_ROUND3.md §5.1).
 * Item 0 is the hero panel for the next vault. Then each of the 20 sectors (500 vaults, one realm) has a sticky
 * header and 50 chapter cards of 10 vaults, shown as a 5 × 2 grid of HUD tiles. The 10th tile of a chapter is
 * its boss vault; every 100th vault is a Grand Vault.
 */

private const val SECTORS = 20
private const val CHAPTERS_PER_SECTOR = Realms.LEVELS_PER_REALM / 10

/** List index of the chapter card holding [level] (hero = 0, each sector = header + 50 chapters). */
private fun chapterIndex(level: Int): Int {
    val ch = (level - 1) / 10
    val s = ch / CHAPTERS_PER_SECTOR
    return 1 + s * (CHAPTERS_PER_SECTOR + 1) + 1 + ch % CHAPTERS_PER_SECTOR
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MapTab() {
    @Suppress("UNUSED_VARIABLE") val rev = Save.rev
    val current = Save.nextLevel
    val state = rememberLazyListState(initialFirstVisibleItemIndex = 0)
    LaunchedEffect(Nav.mapFocus) {
        if (Nav.mapFocus > 0) state.animateScrollToItem(chapterIndex(Save.nextLevel), -120)
    }
    val currentIdx = chapterIndex(current)
    val showJump by remember { derivedStateOf { state.firstVisibleItemIndex > 0 && state.layoutInfo.visibleItemsInfo.none { it.index == currentIdx } } }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 92.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "hero") { HeroPanel(current) }
            for (s in 0 until SECTORS) {
                stickyHeader(key = "sector$s") { SectorHeader(s) }
                items(CHAPTERS_PER_SECTOR, key = { "ch${s * CHAPTERS_PER_SECTOR + it}" }) { j -> ChapterCard(s * CHAPTERS_PER_SECTOR + j, current) }
            }
        }
        AnimatedVisibility(showJump, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 116.dp),
            enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            GameButton("VAULT $current", { Nav.mapFocus++ }, Modifier.width(200.dp), icon = Ico.TARGET, height = 44.dp, fontSize = 14)
        }
    }
}

@Composable
private fun HeroPanel(level: Int) {
    val c = T.c
    val spec = remember(level) { LevelForge.level(level) }
    val realm = Realms.all[Realms.forLevel(level)]
    val sectorStart = Realms.forLevel(level) * Realms.LEVELS_PER_REALM + 1
    val inSector = level - sectorStart
    val tier = Difficulty.tier(spec.difficulty)
    GlassPanel(Modifier.fillMaxWidth(), padding = 18.dp) {
        HudLabel("Sector %02d · %s".format(Realms.forLevel(level) + 1, realm.name), c.accent)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                HudLabel(if (spec.isBoss) "Boss vault" else "Next vault", if (spec.isBoss) c.gold else c.textDim)
                Text(if (level >= 1000) "$level" else "%03d".format(level),
                    style = T.display(54, Color.White).copy(shadow = Shadow(c.accent.copy(alpha = 0.8f), Offset.Zero, 24f)))
            }
            Column(horizontalAlignment = Alignment.End) {
                HudLabel("Difficulty", size = 10)
                Text(tier.uppercase(), style = T.display(16, when (tier) { "Easy" -> c.good; "Medium" -> c.accent; "Hard" -> c.gold; else -> c.bad }))
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            spec.modes.take(3).forEach { m ->
                Box(Modifier.clip(CutCornerShape(6.dp)).border(1.dp, c.stroke, CutCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 5.dp)) {
                    HudLabel(m.title, c.text, 10)
                }
            }
            if (spec.guided) Box(Modifier.clip(CutCornerShape(6.dp)).border(1.dp, c.good.copy(alpha = 0.6f), CutCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 5.dp)) {
                HudLabel("Training", c.good, 10)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            HudLabel("Sector progress", size = 10, modifier = Modifier.weight(1f))
            Text("$inSector / ${Realms.LEVELS_PER_REALM}", style = T.body(12, FontWeight.Bold, c.textDim))
        }
        Spacer(Modifier.height(6.dp))
        SegmentBar(10, (inSector / 50).coerceAtMost(10) + if (inSector % 50 > 0) 1 else 0, Modifier.fillMaxWidth(), 4.dp)
        Spacer(Modifier.height(16.dp))
        StatsRow(listOf("Stars" to "${Save.totalStars}", "Perfect" to "${Save.perfects}", "Best combo" to "${Save.bestCombo}"))
        Spacer(Modifier.height(16.dp))
        GameButton("PLAY VAULT $level", { Nav.levelCard = level }, Modifier.fillMaxWidth(), icon = Ico.PLAY, shine = true, height = 58.dp, fontSize = 18)
    }
}

@Composable
private fun SectorHeader(s: Int) {
    val c = T.c
    val r = Realms.all[s]
    val first = s * Realms.LEVELS_PER_REALM + 1
    val reached = Save.nextLevel >= first
    Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(c.bgTop.copy(alpha = 0.97f), c.bgTop.copy(alpha = 0.88f)))).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).height(30.dp).background(if (reached) c.accent else c.stroke))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            HudLabel("Sector %02d".format(s + 1), if (reached) c.accent else c.textDim, 10)
            Text(r.name.uppercase(), style = T.display(15, if (reached) c.text else c.textDim), maxLines = 1)
        }
        Text("$first–${first + Realms.LEVELS_PER_REALM - 1}", style = T.body(12, FontWeight.Bold, c.textDim))
        if (!reached) { Spacer(Modifier.width(8.dp)); VIcon(Ico.LOCK, 16.dp, c.textDim) }
    }
}

@Composable
private fun ChapterCard(chapter: Int, current: Int) {
    val c = T.c
    val first = chapter * 10 + 1
    val last = first + 9
    var stars = 0
    for (l in first..last) stars += Save.starsOf(l)
    val open = (first..last).any { Save.isUnlocked(it) }
    val hasCurrent = current in first..last
    GlassPanel(Modifier.fillMaxWidth().graphicsLayer { alpha = if (open) 1f else 0.55f }, padding = 12.dp, glow = if (hasCurrent) c.accent else c.stroke, brackets = hasCurrent) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HudLabel("Chapter %03d".format(chapter + 1), if (hasCurrent) c.accent else c.textDim, 10)
            Spacer(Modifier.width(8.dp))
            Text("$first–$last", style = T.body(12, FontWeight.Bold, c.textDim))
            Spacer(Modifier.weight(1f))
            VIcon(Ico.STAR, 14.dp)
            Spacer(Modifier.width(4.dp))
            Text("$stars/30", style = T.body(12, FontWeight.Bold, if (stars == 30) c.gold else c.textDim))
        }
        Spacer(Modifier.height(10.dp))
        for (row in 0..1) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (k in 0 until 5) {
                    val lv = first + row * 5 + k
                    Tile(lv, lv == current, Modifier.weight(1f))
                }
            }
            if (row == 0) Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun Tile(level: Int, isCurrent: Boolean, modifier: Modifier) {
    val c = T.c
    val unlocked = Save.isUnlocked(level)
    val stars = Save.starsOf(level)
    val boss = level % 10 == 0
    val grand = level % 100 == 0
    val tone = if (grand || boss) c.gold else c.accent
    val shape = CutCornerShape(9.dp)
    val pulse = if (isCurrent) {
        val inf = rememberInfiniteTransition(label = "cur")
        inf.animateFloat(0.25f, 0.6f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p").value
    } else 0f
    val fill = when {
        isCurrent -> tone.copy(alpha = pulse)
        grand && stars > 0 -> c.gold.copy(alpha = 0.22f)
        stars > 0 -> c.panelHi
        else -> Color(0x99040810)
    }
    val border = when {
        !unlocked -> c.stroke
        isCurrent -> tone
        boss -> c.gold.copy(alpha = 0.8f)
        stars > 0 -> c.accent.copy(alpha = 0.55f)
        else -> c.accent.copy(alpha = 0.35f)
    }
    Box(modifier.aspectRatio(1f).clip(shape).background(fill)
        .border(if (isCurrent) 2.dp else 1.dp, border, shape)
        .drawWithContent {
            drawContent()
            if (boss && unlocked) cornerBrackets(c.gold, size.width * 0.22f, size.width * 0.08f, 1.5.dp.toPx())
        }
        .pointerInput(level, unlocked) {
            detectTapGestures {
                Sound.click(); Sound.haptic(Sound.Buzz.TICK)
                if (unlocked) Nav.levelCard = level else Nav.lockedCard = level
            }
        }, contentAlignment = Alignment.Center) {
        if (!unlocked) {
            VIcon(Ico.LOCK, 15.dp, c.textDim.copy(alpha = 0.7f))
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (boss) HudLabel(if (grand) "Grand" else "Boss", c.gold, 7)
                Text("$level", maxLines = 1, style = T.display(if (level >= 1000) 11 else if (level >= 100) 13 else 15,
                    if (isCurrent) Color.White else if (boss) c.gold else c.text))
                if (isCurrent) HudLabel("Play", Color.White, 7)
                else Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (i in 0 until 3) Box(Modifier.size(width = 7.dp, height = 3.dp).background(if (i < stars) c.gold else c.stroke))
                }
            }
        }
    }
}
