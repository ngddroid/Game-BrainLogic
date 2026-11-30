package com.ngstudio.brainlogic.core

enum class Metric {
    LEVELS, STARS, PERFECTS, COMBO, BOSSES, DAILY_STREAK, DAILY_TOTAL, BLITZ_SCORE, COINS_EARNED,
    MODE_CLEARED, SKINS_OWNED, THEMES_OWNED, FAST_TAP, HITS,
}

/** [target] is the value to reach (for FAST_TAP: at most this many ms; for MODE_CLEARED: the mode's ordinal). */
data class Achievement(val id: String, val title: String, val desc: String, val metric: Metric, val target: Int, val coins: Int)

object Achievements {
    val all: List<Achievement> = buildList {
        val lv = listOf(1, 5, 10, 25, 50, 100, 250, 500, 1000, 2500, 5000, 10000)
        val lvNames = listOf("First Crack", "Warming Up", "Boss Breaker", "Vault Rookie", "Lock Picker", "Centurion",
            "Safe Cracker", "Realm Walker", "Thousand Locks", "Vault Legend", "Mind Titan", "Grand Master")
        lv.forEachIndexed { i, n -> add(Achievement("lv$n", lvNames[i], "Clear level $n", Metric.LEVELS, n, 20 + 15 * i)) }
        listOf(10, 50, 150, 500, 1500, 5000).forEachIndexed { i, n ->
            add(Achievement("st$n", listOf("Starlight", "Star Collector", "Constellation", "Galaxy Brain", "Supernova", "Star Vault")[i],
                "Earn $n stars", Metric.STARS, n, 30 + 30 * i))
        }
        listOf(5, 25, 100, 500).forEachIndexed { i, n ->
            add(Achievement("pf$n", listOf("Flawless", "Clean Sweep", "Perfectionist", "Untouchable")[i],
                "Clear $n levels with 3 stars", Metric.PERFECTS, n, 40 + 40 * i))
        }
        listOf(10, 25, 50, 100).forEachIndexed { i, n ->
            add(Achievement("cb$n", listOf("On a Roll", "Combo Maker", "Combo King", "Unstoppable")[i],
                "Reach a $n combo", Metric.COMBO, n, 30 + 40 * i))
        }
        listOf(1, 10, 50, 200).forEachIndexed { i, n ->
            add(Achievement("bs$n", listOf("Boss Down", "Boss Hunter", "Boss Slayer", "Boss Legend")[i],
                "Beat $n boss vaults", Metric.BOSSES, n, 40 + 50 * i))
        }
        listOf(3, 7, 30, 100).forEachIndexed { i, n ->
            add(Achievement("ds$n", listOf("Habit", "Weekly Ritual", "Monthly Mind", "Centennial")[i],
                "Keep a $n-day Daily Vault streak", Metric.DAILY_STREAK, n, 50 + 60 * i))
        }
        add(Achievement("dt10", "Daily Regular", "Clear 10 Daily Vaults", Metric.DAILY_TOTAL, 10, 100))
        add(Achievement("dt50", "Daily Devotee", "Clear 50 Daily Vaults", Metric.DAILY_TOTAL, 50, 250))
        listOf(5000, 20000, 50000).forEachIndexed { i, n ->
            add(Achievement("bz$n", listOf("Blitz Starter", "Blitz Ace", "Blitz Storm")[i], "Score $n in Blitz", Metric.BLITZ_SCORE, n, 60 + 70 * i))
        }
        listOf(1000, 10000, 100000).forEachIndexed { i, n ->
            add(Achievement("cn$n", listOf("Coin Pouch", "Coin Chest", "Coin Vault")[i], "Earn $n coins in total", Metric.COINS_EARNED, n, 50 + 100 * i))
        }
        Mode.byIntro.forEach { m ->
            add(Achievement("md_${m.key}", "${m.title} Cracked", "Clear a ${m.title} vault", Metric.MODE_CLEARED, m.ordinal, 25))
        }
        add(Achievement("sk3", "Stylish", "Own 3 block skins", Metric.SKINS_OWNED, 3, 60))
        add(Achievement("sk10", "Collector", "Own every block skin", Metric.SKINS_OWNED, Catalog.skins.size, 300))
        add(Achievement("th3", "Interior Designer", "Own 3 themes", Metric.THEMES_OWNED, 3, 80))
        add(Achievement("th5", "Theme Master", "Own every theme", Metric.THEMES_OWNED, 5, 250))
        add(Achievement("ft400", "Quick Draw", "Answer a cue in under 0.40 s", Metric.FAST_TAP, 400, 40))
        add(Achievement("ft300", "Lightning Reflex", "Answer a cue in under 0.30 s", Metric.FAST_TAP, 300, 80))
        add(Achievement("ht1k", "Thousand Taps", "Answer 1,000 cues correctly", Metric.HITS, 1000, 80))
        add(Achievement("ht10k", "Ten Thousand Taps", "Answer 10,000 cues correctly", Metric.HITS, 10000, 250))
    }
}
