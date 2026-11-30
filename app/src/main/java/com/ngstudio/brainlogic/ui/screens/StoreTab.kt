package com.ngstudio.brainlogic.ui.screens

import android.annotation.SuppressLint
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ngstudio.brainlogic.audio.Sound
import com.ngstudio.brainlogic.core.Catalog
import com.ngstudio.brainlogic.core.Item
import com.ngstudio.brainlogic.core.ItemType
import com.ngstudio.brainlogic.data.Save
import com.ngstudio.brainlogic.godot.Playfield
import com.ngstudio.brainlogic.ui.Nav
import com.ngstudio.brainlogic.ui.components.Btn
import com.ngstudio.brainlogic.ui.components.GameButton
import com.ngstudio.brainlogic.ui.components.GlassPanel
import com.ngstudio.brainlogic.ui.components.Ico
import com.ngstudio.brainlogic.ui.components.MiniBlock
import com.ngstudio.brainlogic.ui.components.SegTabs
import com.ngstudio.brainlogic.ui.components.Title
import com.ngstudio.brainlogic.ui.components.VIcon
import com.ngstudio.brainlogic.ui.components.lighten
import com.ngstudio.brainlogic.ui.dialogs.ConfirmDialog
import com.ngstudio.brainlogic.ui.theme.T
import com.ngstudio.brainlogic.ui.theme.Themes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Skin colours for Compose previews (godot/scripts/skins.gd is the real renderer). */
val skinColors = mapOf(
    "tactical" to (Color(0xFF0B1A2A) to Color(0xFF05101C)),
    "neon" to (Color(0xFF1AC8FF) to Color(0xFF7A1FE8)), "frost" to (Color(0xFFBFEFFF) to Color(0xFF4A8FD8)),
    "molten" to (Color(0xFFFF7A1F) to Color(0xFF8A1606)), "gold" to (Color(0xFFFFE08A) to Color(0xFFB07408)),
    "holo" to (Color(0xFF9AF7FF) to Color(0xFFFF9AF2)), "circuit" to (Color(0xFF1F7A5C) to Color(0xFF06201A)),
    "candy" to (Color(0xFFFF8AD8) to Color(0xFFFF4F9A)), "obsidian" to (Color(0xFF3A2A5A) to Color(0xFF08060E)),
    "aurora" to (Color(0xFF1FE8B0) to Color(0xFF7A3CFF)), "galaxy" to (Color(0xFF3A1A8A) to Color(0xFF0A0A30)),
)

@Composable
fun StoreTab() {
    val c = T.c
    @Suppress("UNUSED_VARIABLE") val rev = Save.rev
    var tab by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf<Item?>(null) }
    var poor by remember { mutableStateOf<Item?>(null) }
    val items = when (tab) { 0 -> Catalog.skins; 1 -> Catalog.themes; 2 -> Catalog.fx; else -> Catalog.powers }
    LazyVerticalGrid(
        GridCells.Fixed(2), Modifier.fillMaxSize().padding(horizontal = 14.dp),
        contentPadding = PaddingValues(top = 104.dp, bottom = 140.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(2) }) {
            Column {
                Title("STORE", 30)
                Spacer(Modifier.height(10.dp))
                SegTabs(listOf("SKINS", "THEMES", "TAP FX", "BOOSTS"), tab, { tab = it })
                if (Save.freeShop) {
                    Spacer(Modifier.height(8.dp))
                    Text("DEBUG BUILD · EVERYTHING IS FREE", style = T.label(10, c.gold), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(4.dp))
            }
        }
        items(items, key = { it.id }) { item ->
            ItemCard(item, onBuy = { if (Save.freeShop || Save.coins >= item.price) confirm = item else poor = item })
        }
    }
    confirm?.let { item ->
        ConfirmDialog(if (Save.freeShop) "GET ${item.name.uppercase()}?" else "BUY ${item.name.uppercase()}?",
            if (Save.freeShop) "${item.blurb}.\nDebug build: free, no coins needed." else "${item.blurb}.\nThis costs ${item.price} coins.",
            if (Save.freeShop) "GET FREE" else "BUY  ${item.price}", c.good,
            onYes = {
                if (Save.buy(item.id)) {
                    Sound.play("sfx_purchase"); Sound.haptic(Sound.Buzz.SUCCESS)
                    Nav.toast = if (item.type == ItemType.POWER) "+1 ${item.name}" else "${item.name} equipped!"
                    if (item.type == ItemType.SKIN) Playfield.skin(item.id)
                    if (item.type == ItemType.FX) Playfield.fx(item.id)
                }
            }, onClose = { confirm = null }, icon = Ico.COIN)
    }
    poor?.let { item ->
        ConfirmDialog("NOT ENOUGH COINS", "${item.name} costs ${item.price} coins. You have ${Save.coins}.\nCrack more vaults to earn coins!", "PLAY A VAULT", c.accent,
            onYes = { Nav.tab = 0; Nav.levelCard = Save.nextLevel }, onClose = { poor = null }, icon = Ico.PLAY)
    }
}

@Composable
private fun ItemCard(item: Item, onBuy: () -> Unit) {
    val c = T.c
    val owned = Save.owns(item.id)
    val equipped = when (item.type) { ItemType.SKIN -> Save.skin == item.id; ItemType.THEME -> Save.theme == item.id; ItemType.FX -> Save.fx == item.id; else -> false }
    GlassPanel(Modifier.fillMaxWidth(), glow = if (equipped) c.good else c.accent, padding = 12.dp) {
        Box(Modifier.fillMaxWidth().height(126.dp).clip(CutCornerShape(8.dp)).background(Brush.verticalGradient(listOf(Color(0x66000000), Color(0x22000000)))), contentAlignment = Alignment.Center) {
            when (item.type) {
                ItemType.SKIN -> SkinPreview(item.id)
                ItemType.THEME -> ThemePreview(item.id)
                ItemType.FX -> FxPreview(item.id)
                ItemType.POWER -> PowerPreview(item.id)
            }
            if (equipped) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).clip(CutCornerShape(4.dp)).background(c.good).padding(horizontal = 6.dp, vertical = 2.dp)) {
                Text("ON", style = T.display(11, Color(0xFF032414)))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(item.name.uppercase(), style = T.display(15), maxLines = 1)
        Text(item.blurb, style = T.body(12, FontWeight.Normal, c.textDim), maxLines = 2, minLines = 2)
        Spacer(Modifier.height(8.dp))
        when {
            item.type == ItemType.POWER -> GameButton(if (Save.freeShop) "FREE" else "${item.price}", onBuy, Modifier.fillMaxWidth(), style = Btn.GOLD, icon = if (Save.freeShop) Ico.PLUS else Ico.COIN, height = 44.dp, fontSize = 16,
                trailing = { Text("· ${Save.powerCount(item.id)}", style = T.display(13, Color(0xFF3A1E00))) })
            equipped -> GameButton("EQUIPPED", {}, Modifier.fillMaxWidth(), style = Btn.DARK, icon = Ico.CHECK, iconTint = c.good, height = 44.dp, fontSize = 14, enabled = false)
            owned -> GameButton("EQUIP", {
                Save.equip(item.id)
                if (item.type == ItemType.SKIN) Playfield.skin(item.id)
                if (item.type == ItemType.FX) Playfield.fx(item.id)
            }, Modifier.fillMaxWidth(), style = Btn.PRIMARY, height = 44.dp, fontSize = 16)
            else -> GameButton(if (Save.freeShop) "FREE" else "${item.price}", onBuy, Modifier.fillMaxWidth(), style = Btn.GOLD, icon = if (Save.freeShop) Ico.GIFT else Ico.COIN, height = 44.dp, fontSize = 16)
        }
    }
}

@SuppressLint("DiscouragedApi")
@Composable
private fun SkinPreview(id: String) {
    val ctx = LocalContext.current
    val res = remember(id) { ctx.resources.getIdentifier("skin_$id", "drawable", ctx.packageName) }
    if (res != 0) {
        Image(painterResource(res), null, Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit)
    } else {
        val (a, b) = skinColors[id] ?: skinColors.getValue("neon")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (r in 0..1) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (k in 0..1) MiniBlock(44.dp, a, b) }
        }
    }
}

@Composable
private fun ThemePreview(id: String) {
    val t = Themes.byId(id)
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(t.bgTop, t.bgBottom))).padding(12.dp)) {
        Column(Modifier.fillMaxWidth().clip(CutCornerShape(6.dp)).background(t.panelHi).border(1.5.dp, Brush.horizontalGradient(listOf(t.accent, t.accent2)), CutCornerShape(6.dp)).padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth(0.7f).height(8.dp).clip(CutCornerShape(4.dp)).background(t.text.copy(alpha = 0.7f)))
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth(0.5f).height(6.dp).clip(CutCornerShape(4.dp)).background(t.textDim.copy(alpha = 0.6f)))
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth(0.8f).height(24.dp).clip(CutCornerShape(6.dp)).background(Brush.verticalGradient(listOf(t.accent.lighten(0.25f), t.accent))))
        }
        Row(Modifier.align(Alignment.BottomCenter), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(t.accent, t.accent2, t.gold).forEach { Box(Modifier.size(14.dp).clip(CutCornerShape(4.dp)).background(it)) }
        }
    }
}

/** A looping mini burst in each Tap FX style. */
@Composable
private fun FxPreview(id: String) {
    val c = T.c
    val inf = rememberInfiniteTransition(label = "fx")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart), label = "t")
    Canvas(Modifier.size(120.dp)) {
        val ctr = Offset(size.width / 2, size.height / 2)
        val n = 14
        val e = 1f - (1f - t) * (1f - t)
        val alpha = (1f - t).coerceIn(0f, 1f)
        for (i in 0 until n) {
            val a = i * 2 * PI / n + 0.3
            val r = size.minDimension * 0.42f * e * (0.7f + (i % 3) * 0.15f)
            val g = when (id) { "bubbles" -> -r * 0.4f; "pixel" -> r * 0.5f * t; "petals" -> r * 0.25f; else -> r * 0.15f * t }
            val p = Offset(ctr.x + (r * cos(a)).toFloat(), ctr.y + (r * sin(a)).toFloat() + g)
            when (id) {
                "sparks" -> drawLine(c.accent.copy(alpha = alpha), ctr + (p - ctr) * 0.7f, p, 5f, StrokeCap.Round)
                "stardust" -> rotate(t * 200f + i * 20, p) { drawPath(Path().apply { moveTo(p.x, p.y - 9); lineTo(p.x + 3, p.y - 3); lineTo(p.x + 9, p.y); lineTo(p.x + 3, p.y + 3); lineTo(p.x, p.y + 9); lineTo(p.x - 3, p.y + 3); lineTo(p.x - 9, p.y); lineTo(p.x - 3, p.y - 3); close() }, Color(0xFFFFE9A8).copy(alpha = alpha)) }
                "lightning" -> if (i % 3 == 0) {
                    val path = Path().apply { moveTo(ctr.x, ctr.y); var q = ctr; for (k in 1..4) { val f = k / 4f; q = Offset(ctr.x + (p.x - ctr.x) * f + if (k % 2 == 0) 8f else -8f, ctr.y + (p.y - ctr.y) * f); lineTo(q.x, q.y) } }
                    drawPath(path, Color(0xFFB8FBFF).copy(alpha = alpha), style = Stroke(4f))
                }
                "bubbles" -> drawCircle(Color.White.copy(alpha = alpha * 0.9f), 6f + 6f * e, p, style = Stroke(2.5f))
                "pixel" -> drawRect(listOf(c.accent2, c.accent, c.gold)[i % 3].copy(alpha = alpha), Offset(p.x - 5, p.y - 5), Size(10f, 10f))
                else -> rotate(i * 40f + t * 120f, p) { drawOval(Color(0xFFFFB3E0).copy(alpha = alpha), Offset(p.x - 5, p.y - 9), Size(10f, 18f)) }
            }
        }
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = alpha * 0.8f), Color.Transparent), ctr, 40f * (0.5f + e)), 40f * (0.5f + e), ctr)
    }
}

@Composable
private fun PowerPreview(id: String) {
    val c = T.c
    val (icon, col) = when (id) { "peek" -> Ico.EYE to c.accent; "freeze" -> Ico.SNOW to Color(0xFFBFF4FF); "shield" -> Ico.SHIELD to Color(0xFF9BE8FF); else -> Ico.HEART to c.bad }
    Box(contentAlignment = Alignment.Center) {
        Box(Modifier.size(96.dp).clip(CutCornerShape(24.dp)).background(Brush.radialGradient(listOf(col.copy(alpha = 0.4f), Color.Transparent))))
        VIcon(icon, 64.dp, col)
        Text("×${Save.powerCount(id)}", style = T.display(16, Color.White), modifier = Modifier.align(Alignment.BottomEnd), textAlign = TextAlign.End)
    }
}

