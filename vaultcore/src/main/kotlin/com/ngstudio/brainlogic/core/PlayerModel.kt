package com.ngstudio.brainlogic.core

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * A simulated player. Reaction time is log-normal around [rtMs]. [span] is how many block positions they can hold,
 * [encodeMs] how long one block takes to memorise, [focus] resistance to misleading cues, [track] accuracy per swap,
 * [logic] skill with rotations and rule flips, and [lapse] the chance of a careless slip on any tap.
 */
data class Player(
    val name: String,
    val rtMs: Double,
    val rtSigma: Double,
    val span: Double,
    val encodeMs: Double,
    val focus: Double,
    val track: Double,
    val logic: Double,
    val lapse: Double,
) {
    /** A random variation of this player, for Monte Carlo runs (people differ, and so do days). */
    fun jitter(rng: Rng): Player = copy(
        rtMs = rtMs * exp(0.10 * rng.gaussian()),
        span = (span + 0.5 * rng.gaussian()).coerceAtLeast(2.5),
        encodeMs = encodeMs * exp(0.10 * rng.gaussian()),
        focus = (focus + 0.04 * rng.gaussian()).coerceIn(0.2, 0.98),
        track = (track + 0.008 * rng.gaussian()).coerceIn(0.8, 0.995),
        logic = (logic + 0.03 * rng.gaussian()).coerceIn(0.5, 0.99),
        lapse = (lapse * exp(0.2 * rng.gaussian())).coerceIn(0.001, 0.08),
    )
}

object Players {
    val NOVICE = Player("novice", rtMs = 900.0, rtSigma = 0.34, span = 5.0, encodeMs = 520.0, focus = 0.55, track = 0.93, logic = 0.80, lapse = 0.020)
    val AVERAGE = Player("average", rtMs = 720.0, rtSigma = 0.30, span = 6.5, encodeMs = 420.0, focus = 0.70, track = 0.955, logic = 0.88, lapse = 0.012)
    val SKILLED = Player("skilled", rtMs = 560.0, rtSigma = 0.26, span = 8.5, encodeMs = 330.0, focus = 0.85, track = 0.975, logic = 0.95, lapse = 0.006)
    val all = listOf(NOVICE, AVERAGE, SKILLED)

    /**
     * Five variations around the average player (weaker and stronger days, memory and speed). The forge tunes to
     * their mean, so levels stay fair for a real crowd and not only for one exact profile.
     */
    val crowd: List<Player> = listOf(
        AVERAGE,
        AVERAGE.copy(span = AVERAGE.span - 0.7, encodeMs = AVERAGE.encodeMs * 1.1),
        AVERAGE.copy(span = AVERAGE.span + 0.7, encodeMs = AVERAGE.encodeMs * 0.9),
        AVERAGE.copy(rtMs = AVERAGE.rtMs * 1.12, focus = AVERAGE.focus - 0.05, lapse = AVERAGE.lapse * 1.25),
        AVERAGE.copy(rtMs = AVERAGE.rtMs * 0.9, focus = AVERAGE.focus + 0.05, lapse = AVERAGE.lapse * 0.8),
    )
}

/**
 * Predicts how likely a player is to clear each cue or round of a level, and the whole level.
 * The forge uses it to tune timings so that the average player wins at the target rate;
 * the tests replay it as Monte Carlo runs to prove every level is fair.
 */
object PlayerModel {

    fun trialSuccess(p: Player, level: LevelSpec): DoubleArray {
        val out = ArrayList<Double>(level.trials)
        for (ph in level.phases) phaseTrials(p, ph, level.guided, level.softTimer, out)
        return out.toDoubleArray()
    }

    private fun kindFactor(ph: PhaseSpec): Double {
        val k = ph.labels.firstOrNull()?.kind
        val base = when (k) {
            LabelKind.LET -> 1.06
            LabelKind.GLY -> 1.14
            LabelKind.COL -> 1.18
            else -> 1.0
        }
        return if (Modifier.MIXED in ph.modifiers) base + 0.08 else base
    }

    /** Probability of holding [n] items after [memMs] of study. */
    private fun recall(p: Player, n: Int, memMs: Int, kindF: Double): Double {
        val r = memMs / (n * p.encodeMs * kindF)
        // Longer study lets people chunk (rows, pairs), stretching their span a little.
        val chunk = 1.0 + 0.35 * ln(1.0 + r)
        val cap = min(1.0, p.span * chunk / n).pow(0.65)
        return cap * (1.0 - exp(-3.0 * r * r))
    }

    private fun phaseTrials(p: Player, ph: PhaseSpec, guided: Boolean, soft: Boolean, out: MutableList<Double>) {
        if (guided) { repeat(ph.trials) { out += 1.0 }; return }
        val timed = ph.cueMs > 0 && !soft
        val n = ph.blocks
        if (ph.mode.family == Family.SEQUENCE) {
            for (r in ph.rounds) out += roundSuccess(p, ph, r, timed)
            return
        }
        val kindF = kindFactor(ph)
        var know = if (ph.labelsVisible) 1.0 else recall(p, n, ph.memorizeMs, kindF)
        val inter = ph.interludes.groupBy { it.atCue }
        var spunRecently = 0
        for ((i, cue) in ph.cues.withIndex()) {
            inter[i]?.forEach { il ->
                when (il) {
                    is Swaps -> {
                        val e = (1.0 - p.track) * (450.0 / il.ms).pow(1.5) * sqrt(n / 6.0)
                        know *= (1.0 - e.coerceIn(0.0, 0.9)).pow(il.pairs.size)
                    }
                    is Spin -> {
                        val hard = il.op == SpinOp.CW90 || il.op == SpinOp.CW270
                        know *= 1.0 - (1.0 - p.logic) * (if (hard) 0.45 else 0.25)
                        spunRecently = 3
                    }
                    is Reseal -> know = recall(p, n, il.memorizeMs, kindF)
                }
            }
            val s: Double
            if (cue.nogo) {
                s = 1.0 - p.lapse - (1.0 - p.focus) * 0.12
            } else {
                val t = cue.targets.size
                val kT = know.pow(t)
                val ans = kT + (1.0 - kT) * (1.0 / n).pow(t)
                var interf = p.lapse + (1.0 - p.focus) * 0.025 * kindF
                if (cue.trap) interf += (1.0 - p.focus) * 0.04
                if (cue.mirror) interf += (1.0 - p.logic) * 0.09
                if (cue.token.startsWith("w:")) interf += (1.0 - p.focus) * 0.05
                if (cue.token.startsWith("i:")) interf += (1.0 - p.focus) * 0.09
                if (Modifier.BLINK in ph.modifiers) interf += (1.0 - p.focus) * 0.02
                var m = p.rtMs * kindF * (1.0 + 0.04 * (n - 4))
                if (cue.mirror) m += 260
                if (cue.token.startsWith("s:")) m += 650
                if (cue.token.startsWith("w:") || cue.token.startsWith("i:")) m += 240
                if (spunRecently > 0) m += 120
                if (t > 1) m *= 1.75
                if (Modifier.DRIFT in ph.modifiers) m *= 1.06
                val late = if (timed) lateProb(m, p.rtSigma, ph.cueMs.toDouble()) else 0.0
                s = (1.0 - late) * ans * (1.0 - interf.coerceIn(0.0, 0.6))
            }
            out += s.coerceIn(0.0, 1.0)
            if (!cue.nogo) know += (1.0 - know) * 0.85 * cue.targets.size / n
            if (spunRecently > 0) spunRecently--
        }
    }

    private fun roundSuccess(p: Player, ph: PhaseSpec, r: Round, timed: Boolean): Double {
        val n = ph.blocks
        val k = r.slots.size
        val slip = (1.0 - p.lapse * 1.5).pow(k)
        val tapLate = if (timed) lateProb(p.rtMs * 0.85, p.rtSigma, ph.cueMs.toDouble()) else 0.0
        val taps = (1.0 - tapLate).pow(k)
        val rec = when (ph.mode) {
            Mode.ECHO -> {
                val spanE = p.span * 0.85 * (if (r.reverse) 0.82 else 1.0)
                var q = if (k <= spanE) 1.0 else (spanE / k).pow(2.2)
                if (ph.memorizeMs < 500) q *= (ph.memorizeMs / 500.0).pow(0.35)
                q * (1.0 - 0.005 * (n - 4))
            }
            Mode.FLASH -> {
                val cap = p.span * 0.9 + 1.0
                val t = ph.memorizeMs / (k * 160.0)
                min(1.0, cap / k).pow(1.8) * (1.0 - exp(-3.0 * t * t)) * (1.0 - 0.004 * (n - 9).coerceAtLeast(0))
            }
            Mode.COUNT -> {
                val cap = p.span * 0.9 + 0.5
                val t = ph.memorizeMs / (k * p.encodeMs * 0.8)
                min(1.0, cap / k).pow(1.9) * (1.0 - exp(-3.0 * t * t))
            }
            else -> 1.0
        }
        return (slip * taps * rec).coerceIn(0.0, 1.0)
    }

    /** P(log-normal reaction time with median [medianMs] exceeds [limitMs]). */
    fun lateProb(medianMs: Double, sigma: Double, limitMs: Double): Double {
        if (limitMs <= 0) return 0.0
        val z = (ln(limitMs) - ln(medianMs)) / sigma
        return 1.0 - phi(z)
    }

    /** Standard normal CDF (Abramowitz–Stegun 7.1.26). */
    fun phi(z: Double): Double {
        val x = abs(z) / sqrt(2.0)
        val t = 1.0 / (1.0 + 0.3275911 * x)
        val y = 1.0 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * exp(-x * x)
        return if (z >= 0) 0.5 * (1.0 + y) else 0.5 * (1.0 - y)
    }

    /** Exact chance of finishing with fewer misses than lives (each trial independent). */
    fun winProbability(success: DoubleArray, lives: Int): Double {
        if (lives <= 0) return 0.0
        // dp[m] = P(exactly m misses so far), m < lives; anything >= lives is a loss.
        var dp = DoubleArray(lives); dp[0] = 1.0
        for (s in success) {
            val nx = DoubleArray(lives)
            for (m in 0 until lives) {
                val v = dp[m]; if (v == 0.0) continue
                nx[m] += v * s
                if (m + 1 < lives) nx[m + 1] += v * (1.0 - s)
            }
            dp = nx
        }
        return dp.sum()
    }

    fun winProbability(p: Player, level: LevelSpec): Double =
        if (level.guided) 1.0 else winProbability(trialSuccess(p, level), level.lives)

    /** Mean win probability over [Players.crowd]. */
    fun crowdWin(level: LevelSpec): Double =
        if (level.guided) 1.0 else Players.crowd.sumOf { winProbability(trialSuccess(it, level), level.lives) } / Players.crowd.size

    /** Monte Carlo win rate: [runs] varied copies of [p] play [level]. */
    fun simulate(p: Player, level: LevelSpec, runs: Int, rng: Rng): Double {
        if (level.guided) return 1.0
        var wins = 0
        repeat(runs) {
            val q = p.jitter(rng)
            val s = trialSuccess(q, level)
            var misses = 0
            for (x in s) { if (rng.nextDouble() >= x) { misses++; if (misses >= level.lives) break } }
            if (misses < level.lives) wins++
        }
        return wins.toDouble() / runs
    }
}
