package com.ngstudio.brainlogic.core

/** Color Clash colors (ARGB) and their words. Each also has a pattern so color-blind players can play. */
object Palette {
    val colorNames = listOf("RED", "BLUE", "GREEN", "YELLOW", "PURPLE", "ORANGE", "PINK", "CYAN")
    val colors = longArrayOf(0xFFFF3B4E, 0xFF2F7BFF, 0xFF2BD66B, 0xFFFFD234, 0xFFA24BFF, 0xFFFF8A1F, 0xFFFF5FC8, 0xFF22E3F0)
    val patterns = listOf("dots", "stripes", "rings", "zigzag", "grid", "waves", "diamonds", "plus")
}

/**
 * 20 realms of 500 levels each: 10 looks, then their "Overdrive" night remixes.
 * The Godot side keeps the same order in godot/scripts/realms.gd.
 */
data class Realm(val index: Int, val name: String, val tagline: String, val top: Long, val bottom: Long, val accent: Long, val glow: Long)

object Realms {
    const val LEVELS_PER_REALM = 500

    private val base = listOf(
        Realm(0, "Neon Circuit", "Where every vault begins", 0xFF0B1033, 0xFF1A0B3D, 0xFF22E3F0, 0xFFFF3CAC),
        Realm(1, "Crystal Caverns", "Light bends in the deep", 0xFF0A1A2E, 0xFF23104A, 0xFF8BE9FF, 0xFFB57BFF),
        Realm(2, "Abyss Reef", "Vaults beneath the waves", 0xFF021A2B, 0xFF003D4D, 0xFF2BF5C8, 0xFF3DA8FF),
        Realm(3, "Solar Forge", "Molten locks, golden keys", 0xFF2A0A06, 0xFF4A1804, 0xFFFFB238, 0xFFFF5A1F),
        Realm(4, "Frost Core", "Frozen in perfect order", 0xFF06142B, 0xFF0F2E4F, 0xFFBFF4FF, 0xFF6FC7FF),
        Realm(5, "Jade Ruins", "Ancient puzzles wake", 0xFF051A12, 0xFF0F3320, 0xFF5CFF9D, 0xFFFFE066),
        Realm(6, "Nebula Drift", "Stars that never sit still", 0xFF0A0420, 0xFF2A0A3F, 0xFFFF7AF5, 0xFF7A8CFF),
        Realm(7, "Candy Lab", "Sweet, sticky, tricky", 0xFF2A0A2A, 0xFF4A1542, 0xFFFF8AD8, 0xFF7DF2FF),
        Realm(8, "Mirage Dunes", "Nothing is where it seems", 0xFF2B1506, 0xFF4A2A0C, 0xFFFFD27A, 0xFFFF8A5C),
        Realm(9, "Shadow Temple", "The final vaults", 0xFF0A0A14, 0xFF1F0A1A, 0xFFFF4D6D, 0xFFB38CFF),
    )

    val all: List<Realm> = base + base.map {
        it.copy(index = it.index + 10, name = "${it.name} Overdrive", tagline = "Night remix: ${it.tagline.lowercase()}",
            top = darken(it.top), bottom = darken(it.bottom), accent = it.glow, glow = it.accent)
    }

    fun forLevel(level: Int): Int = ((level - 1).coerceAtLeast(0) / LEVELS_PER_REALM).coerceIn(0, all.size - 1)

    private fun darken(c: Long): Long {
        val r = ((c shr 16) and 0xFF) * 6 / 10
        val g = ((c shr 8) and 0xFF) * 6 / 10
        val b = (c and 0xFF) * 7 / 10
        return 0xFF000000L or (r shl 16) or (g shl 8) or b
    }
}
