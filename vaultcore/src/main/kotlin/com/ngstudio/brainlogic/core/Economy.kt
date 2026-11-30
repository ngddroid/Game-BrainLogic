package com.ngstudio.brainlogic.core

enum class ItemType { SKIN, THEME, FX, POWER }

data class Item(val id: String, val type: ItemType, val name: String, val price: Int, val blurb: String)

/** Everything in the store (docs/MASTER_SCRIPT.md §5). The first item of each type is free and owned from the start. */
object Catalog {
    val skins = listOf(
        Item("tactical", ItemType.SKIN, "Tactical", 0, "Sharp HUD tiles in your theme colour"),
        Item("neon", ItemType.SKIN, "Neon Glass", 0, "Clear glass with a neon core"),
        Item("frost", ItemType.SKIN, "Frost Crystal", 400, "Icy facets that sparkle"),
        Item("molten", ItemType.SKIN, "Molten Core", 700, "Glowing lava under black rock"),
        Item("gold", ItemType.SKIN, "Royal Gold", 1200, "Polished gold with a ruby heart"),
        Item("holo", ItemType.SKIN, "Hologram", 1600, "Shifting rainbow light"),
        Item("circuit", ItemType.SKIN, "Circuit", 2000, "Live circuit traces"),
        Item("candy", ItemType.SKIN, "Candy Gel", 2600, "Sweet, squishy, shiny"),
        Item("obsidian", ItemType.SKIN, "Obsidian", 3200, "Dark volcanic glass with violet veins"),
        Item("aurora", ItemType.SKIN, "Aurora", 4200, "Northern lights in a box"),
        Item("galaxy", ItemType.SKIN, "Galaxy", 6000, "A tiny universe in every block"),
    )
    val themes = listOf(
        Item("cyber", ItemType.THEME, "Cyber Night", 0, "Neon cyan and magenta"),
        Item("royal", ItemType.THEME, "Royal Gold", 1500, "Deep purple and gold"),
        Item("ocean", ItemType.THEME, "Ocean Pulse", 2500, "Teal waves and coral"),
        Item("sakura", ItemType.THEME, "Sakura Bloom", 3500, "Soft pink blossoms"),
        Item("ember", ItemType.THEME, "Ember Forge", 5000, "Fire orange and charcoal"),
    )
    val fx = listOf(
        Item("sparks", ItemType.FX, "Sparks", 0, "Bright spark burst"),
        Item("stardust", ItemType.FX, "Stardust", 300, "Twinkling star shower"),
        Item("lightning", ItemType.FX, "Lightning", 900, "Electric arcs"),
        Item("bubbles", ItemType.FX, "Bubbles", 1400, "Popping bubbles"),
        Item("pixel", ItemType.FX, "Pixel Pop", 2200, "Retro pixel confetti"),
        Item("petals", ItemType.FX, "Petals", 3000, "Drifting flower petals"),
    )
    val powers = listOf(
        Item("peek", ItemType.POWER, "Peek", 60, "Flash every hidden symbol for a moment"),
        Item("freeze", ItemType.POWER, "Freeze", 80, "Stop the timer for 5 seconds"),
        Item("shield", ItemType.POWER, "Shield", 100, "Absorbs your next mistake"),
        Item("heart", ItemType.POWER, "+1 Heart", 120, "Start a vault with an extra heart"),
    )
    val all = skins + themes + fx + powers
    fun byId(id: String): Item? = all.firstOrNull { it.id == id }
    val freeIds: Set<String> = (all.filter { it.price == 0 }).map { it.id }.toSet()
}

/** Coin rewards. */
object Rewards {
    val dailyLogin = intArrayOf(50, 75, 100, 150, 200, 250, 400)
    const val STARS_PER_CHEST = 30
    const val CHEST_COINS = 150
    const val CONTINUE_COST = 150
    val spinWheel = listOf("c:25", "c:50", "p:peek", "c:75", "c:100", "p:shield", "c:150", "c:250")
    val spinWeights = intArrayOf(22, 20, 12, 16, 12, 8, 7, 3)

    fun base(level: Int): Int = 20 + (level / 50).coerceAtMost(40)

    /**
     * Coins for clearing a level. First clears pay in full; replays pay a quarter, plus 10 for each new star.
     */
    fun levelCoins(level: Int, kind: LevelKind, stars: Int, firstClear: Boolean, previousStars: Int): Int {
        val mult = when (kind) { LevelKind.BOSS -> 3; LevelKind.GRAND -> 5; else -> 1 }
        val full = (base(level) + 5 * stars) * mult
        val newStars = (stars - previousStars).coerceAtLeast(0)
        return if (firstClear) full else full / 4 + 10 * newStars
    }

    fun dailyVault(streak: Int): Int = (120 + 10 * streak).coerceAtMost(300)
    fun blitz(score: Int): Int = (score / 100).coerceAtMost(150)
}
