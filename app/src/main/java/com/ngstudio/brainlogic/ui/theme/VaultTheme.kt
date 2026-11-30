package com.ngstudio.brainlogic.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ngstudio.brainlogic.data.Save

/**
 * "Vault HUD" design system (docs/POLISH_ROUND3.md §4): dark-first, one accent colour per theme,
 * Orbitron for display text and Chakra Petch for labels and body.
 */
@Immutable
data class VaultColors(
    val id: String,
    val bgTop: Color,
    val bgBottom: Color,
    /** Panel fill. */
    val panel: Color,
    /** Slightly lighter surface (pressed rows, chips). */
    val panelHi: Color,
    /** Hairlines and inactive strokes. */
    val stroke: Color,
    /** The one accent colour. */
    val accent: Color,
    /** Secondary accent (used sparingly: ads, highlights). */
    val accent2: Color,
    val gold: Color = Color(0xFFFFC83D),
    val text: Color = Color(0xFFEAF6FF),
    val textDim: Color = Color(0xFF7F93AD),
    val good: Color = Color(0xFF3DF58F),
    val bad: Color = Color(0xFFFF4D6D),
    /** Text drawn on the accent fill. */
    val onAccent: Color = Color(0xFF021016),
)

object Themes {
    val cyber = VaultColors("cyber", Color(0xFF04070F), Color(0xFF08101F), Color(0xF00A1424), Color(0xFF0F1D32), Color(0xFF1C3550), Color(0xFF00E5FF), Color(0xFF7C8CFF))
    val royal = VaultColors("royal", Color(0xFF09060F), Color(0xFF130B1D), Color(0xF0150F22), Color(0xFF1F1630), Color(0xFF3A2A52), Color(0xFFFFC83D), Color(0xFFB98CFF), onAccent = Color(0xFF1E1300))
    val ocean = VaultColors("ocean", Color(0xFF020D0E), Color(0xFF051819), Color(0xF00A1D20), Color(0xFF0F2A2E), Color(0xFF1A4048), Color(0xFF2BF5C8), Color(0xFFFF8A6B))
    val sakura = VaultColors("sakura", Color(0xFF0D060B), Color(0xFF170A15), Color(0xF0190D17), Color(0xFF241322), Color(0xFF4A2340), Color(0xFFFF8AD8), Color(0xFFC7A6FF), onAccent = Color(0xFF22061A))
    val ember = VaultColors("ember", Color(0xFF0D0604), Color(0xFF180B07), Color(0xF01B100B), Color(0xFF261710), Color(0xFF4A2A1A), Color(0xFFFF8A1F), Color(0xFFFFD27A), onAccent = Color(0xFF1E0B00))
    val all = listOf(cyber, royal, ocean, sakura, ember)
    fun byId(id: String) = all.firstOrNull { it.id == id } ?: cyber
}

@Immutable
data class VaultFonts(val display: FontFamily, val body: FontFamily)

val LocalVault = staticCompositionLocalOf { Themes.cyber }
val LocalFonts = staticCompositionLocalOf<VaultFonts> { error("fonts not provided") }

@Composable
fun VaultTheme(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val fonts = remember {
        val am = ctx.assets
        VaultFonts(
            display = FontFamily(
                Font("fonts/orbitron.ttf", am, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
                Font("fonts/orbitron.ttf", am, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
                Font("fonts/orbitron.ttf", am, FontWeight.Black, variationSettings = FontVariation.Settings(FontVariation.weight(900))),
            ),
            body = FontFamily(
                Font("fonts/chakrapetch_semibold.ttf", am, FontWeight.Normal),
                Font("fonts/chakrapetch_semibold.ttf", am, FontWeight.SemiBold),
                Font("fonts/chakrapetch_bold.ttf", am, FontWeight.Bold),
                Font("fonts/chakrapetch_bold.ttf", am, FontWeight.Black),
            ),
        )
    }
    val colors = Themes.byId(Save.theme)
    CompositionLocalProvider(LocalVault provides colors, LocalFonts provides fonts, content = content)
}

object T {
    val c: VaultColors @Composable get() = LocalVault.current
    val f: VaultFonts @Composable get() = LocalFonts.current

    /** Orbitron display text. Orbitron is wide, so sizes are scaled down to keep the old call sites balanced. */
    @Composable fun display(size: Int, color: Color = c.text, weight: FontWeight = FontWeight.Black) =
        TextStyle(fontFamily = f.display, fontWeight = weight, fontSize = (size * 0.8f).sp, color = color, letterSpacing = (size * 0.045f).sp)

    /** Chakra Petch body text. */
    @Composable fun body(size: Int, weight: FontWeight = FontWeight.Normal, color: Color = c.text) =
        TextStyle(fontFamily = f.body, fontSize = size.sp, fontWeight = weight, color = color, lineHeight = (size * 1.35f).sp)

    /** Small uppercase HUD label with wide tracking ("D A I L Y  S T R E A K"). */
    @Composable fun label(size: Int = 11, color: Color = c.textDim) =
        TextStyle(fontFamily = f.body, fontSize = size.sp, fontWeight = FontWeight.Bold, color = color, letterSpacing = (size * 0.28f).sp)
}
