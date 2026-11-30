package com.ngstudio.brainlogic.core

import kotlin.math.ln
import kotlin.math.sqrt

/**
 * The difficulty curve (docs/MASTER_SCRIPT.md §4).
 * [score] is the public difficulty number. [targetWin] is the win rate the forge tunes each level to, for the
 * average simulated player. It falls strictly from level to level, so every level is harder than the one before.
 */
object Difficulty {
    const val MAX_LEVEL = 10_000
    const val BOSS_BONUS = 8.0

    fun score(level: Int, kind: LevelKind = LevelKind.NORMAL): Double {
        val base = if (level <= 10) 0.4 * level else 4.0 + 96.0 * sqrt((level - 10).toDouble() / (MAX_LEVEL - 10))
        val bonus = when (kind) { LevelKind.BOSS -> BOSS_BONUS; LevelKind.GRAND -> BOSS_BONUS + 2.0; else -> 0.0 }
        return (base + bonus).coerceAtMost(100.0)
    }

    /** Knots (level, average-player win rate), interpolated linearly in ln(level). */
    private val knots = listOf(11 to 0.97, 100 to 0.92, 1000 to 0.80, 5000 to 0.65, 10000 to 0.55)

    fun baseTargetWin(level: Int): Double {
        if (level <= 10) return 1.0
        val l = level.coerceAtMost(MAX_LEVEL).toDouble()
        for (i in 0 until knots.size - 1) {
            val (l0, w0) = knots[i]; val (l1, w1) = knots[i + 1]
            if (l <= l1) {
                val t = (ln(l) - ln(l0.toDouble())) / (ln(l1.toDouble()) - ln(l0.toDouble()))
                return w0 + (w1 - w0) * t
            }
        }
        return knots.last().second
    }

    fun targetWin(level: Int, kind: LevelKind): Double = when (kind) {
        LevelKind.BOSS -> baseTargetWin(level) - 0.08
        LevelKind.GRAND -> baseTargetWin(level) - 0.10
        LevelKind.DAILY -> baseTargetWin(level) - 0.04
        else -> baseTargetWin(level)
    }

    /** Lowest acceptable average-player win rate (the validator fails the build below this). */
    fun minWin(level: Int, kind: LevelKind): Double = targetWin(level, kind) - 0.06

    /** The skilled player must win at least this often on every level, so every level is beatable. */
    const val SKILLED_FLOOR = 0.60

    fun tier(score: Double): String = when {
        score < 8 -> "Easy"
        score < 18 -> "Medium"
        score < 32 -> "Hard"
        score < 50 -> "Expert"
        score < 72 -> "Master"
        else -> "Legend"
    }
}
