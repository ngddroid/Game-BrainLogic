package com.ngstudio.brainlogic.core

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Builds every vault from its level number, deterministically (docs/MASTER_SCRIPT.md §3–§4).
 *
 * 1. Levels 1–10 are hand-written tutorials that cannot be lost.
 * 2. From level 11, the difficulty score D picks the structure: modes, board size, cue count, swaps, modifiers.
 * 3. A tuner then sets every timing (memorise, cue, swap, spin) so the average simulated player wins at the
 *    target rate for that level, never going below human limits.
 */
object LevelForge {
    const val MAX_LEVEL = Difficulty.MAX_LEVEL
    private const val SALT = 0x5EEDBA11L
    const val GUIDED_LIVES = 99

    private val cache = object : LinkedHashMap<Int, LevelSpec>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, LevelSpec>?) = size > 48
    }

    fun level(n: Int): LevelSpec {
        require(n in 1..MAX_LEVEL) { "level $n out of range" }
        synchronized(cache) { cache[n]?.let { return it } }
        val spec = if (n <= 10) tutorial(n) else forge(n)
        synchronized(cache) { cache[n] = spec }
        return spec
    }

    fun kindOf(n: Int): LevelKind = when {
        n % 100 == 0 -> LevelKind.GRAND
        n % 10 == 0 -> LevelKind.BOSS
        else -> LevelKind.NORMAL
    }

    // ------------------------------------------------------------------ tutorials (levels 1–10)

    private fun num(v: Int) = Label(LabelKind.NUM, v)

    private fun tutorial(n: Int): LevelSpec {
        val rng = Rng(Rng.mix(SALT, n.toLong()))
        val ordered = (1..4).map(::num)
        fun shuffledLabels(): List<Label> {
            while (true) { val l = rng.shuffled(ordered); if (l != ordered) return l }
        }
        fun phase(labels: List<Label>, mem: Int, cues: Int, traps: Set<Int> = emptySet(), cueMs: Int = 0,
                  visible: Boolean = false, hint: Int = 0, reseal: Int = -1): PhaseSpec {
            val b = PointBuilder(Mode.NUMBER, 2, 2, labels, rng)
            val resealLabels = if (reseal >= 0) shuffledLabels() else null
            val il = if (reseal >= 0) listOf(Reseal(reseal, resealLabels!!, mem)) else emptyList()
            val cl = b.cues(cues, trapAt = traps, interludes = il, avoidTraps = traps.isEmpty())
            return PhaseSpec(Mode.NUMBER, 2, 2, labels, if (visible) 0 else mem, cueMs, cues = cl, interludes = il,
                labelsVisible = visible, hintAfterMs = hint)
        }
        val (phases, tip) = when (n) {
            1 -> listOf(phase(ordered, 0, 4, visible = true, hint = 3000)) to
                "Tap the block that owns the number. Here the numbers stay visible."
            2 -> listOf(phase(ordered, 4000, 4, hint = 4000)) to "Memorise the four numbers. Then they hide."
            3 -> listOf(phase(ordered, 3500, 5, hint = 5000)) to "The number shows up in the wrong block. Tap its home."
            4 -> listOf(phase(ordered, 3500, 6, traps = setOf(3))) to "Careful: if a number appears in its own block, tap that block."
            5 -> listOf(phase(ordered, 3200, 6, traps = setOf(4))) to "Answer in a row to build a combo and play a melody."
            6 -> listOf(phase(shuffledLabels(), 3200, 6, cueMs = 4000)) to "Fast answers earn bonus coins. The timer can't fail you yet."
            7 -> listOf(phase(shuffledLabels(), 3000, 7, cueMs = 3500)) to "Every vault has a new layout."
            8 -> listOf(phase(shuffledLabels(), 3000, 8, cueMs = 3500, reseal = 4)) to "Halfway, the vault re-seals with new numbers. Memorise again!"
            9 -> listOf(phase(shuffledLabels(), 2800, 8, traps = setOf(2, 6), cueMs = 3200)) to "Last warm-up before your first boss vault."
            else -> listOf(phase(shuffledLabels(), 3000, 5, cueMs = 3200), phase(shuffledLabels(), 3000, 5, cueMs = 3200)) to
                "Boss vault: crack both lock rings."
        }
        return LevelSpec(n, if (n == 10) LevelKind.BOSS else LevelKind.NORMAL, 0, GUIDED_LIVES, guided = true,
            softTimer = true, phases = phases, difficulty = Difficulty.score(n), targetWin = 1.0, predictedWin = 1.0,
            tip = tip, seed = Rng.mix(SALT, n.toLong()))
    }

    // ------------------------------------------------------------------ level 11+

    /** Weighted mode choice: recently introduced modes come up more often; Number Lock never disappears. */
    private fun modeWeights(n: Int, avail: List<Mode>): List<Pair<Mode, Double>> = avail.map { m ->
        val recent = 2.2 * exp(-(n - m.intro) / 450.0)
        m to (1.0 + recent + if (m == Mode.NUMBER) 0.3 else 0.0)
    }

    private fun weightedPick(rng: Rng, items: List<Pair<Mode, Double>>): Mode {
        val total = items.sumOf { it.second }
        var r = rng.nextDouble() * total
        for ((m, w) in items) { r -= w; if (r <= 0) return m }
        return items.last().first
    }

    fun available(n: Int): List<Mode> = Mode.entries.filter { it.intro <= n }

    /** A mode is "fresh" for its first nine levels; those levels are dedicated to it. */
    fun freshMode(n: Int): Mode? = Mode.entries.filter { n >= it.intro && n < it.intro + 9 && it.intro > 1 }.maxByOrNull { it.intro }

    fun freshModifier(n: Int): Modifier? = Modifier.entries.filter { n >= it.intro && n < it.intro + 9 }.maxByOrNull { it.intro }

    fun modeFor(n: Int): Mode {
        freshMode(n)?.let { return it }
        val avail = available(n)
        if (avail.size == 1) return avail[0]
        val chapter = (n - 1) / 10
        val pos = (n - 1) % 10 + 1
        val crng = Rng(Rng.mix(SALT + 7, chapter.toLong()))
        val main = weightedPick(crng, modeWeights(n, avail))
        if (pos == 4 || pos == 7) {
            val others = modeWeights(n, avail).filter { it.first != main }
            return weightedPick(Rng(Rng.mix(SALT + 11, n.toLong())), others)
        }
        return main
    }

    private fun bossModes(n: Int, count: Int, rng: Rng): List<Mode> {
        val avail = available(n)
        val picks = ArrayList<Mode>()
        freshMode(n - 1)?.let { picks += it }
        val pool = modeWeights(n, avail).toMutableList()
        while (picks.size < count && pool.isNotEmpty()) {
            val m = weightedPick(rng, pool)
            pool.removeAll { it.first == m }
            if (m !in picks) picks += m
        }
        while (picks.size < count) picks += Mode.NUMBER
        return picks.take(count)
    }

    private fun maxPointBlocks(n: Int) = when { n < 21 -> 4; n < 51 -> 6; n < 401 -> 8; n < 801 -> 9; n < 1501 -> 12; else -> 16 }
    private fun minPointBlocks(n: Int) = when { n < 500 -> 4; n < 1500 -> 6; n < 4000 -> 8; else -> 9 }

    private fun modeBlockCap(mode: Mode, n: Int): Int = when (mode) {
        Mode.COLOR -> 8
        Mode.SUM -> 12
        Mode.SHUFFLE -> if (n < 3000) 9 else 12
        Mode.SPIN -> if (n < 2500) 9 else 16
        else -> 16
    }

    private fun pickBlocks(mode: Mode, n: Int, d: Double, rng: Rng, fresh: Boolean): Int {
        val (lo, hi) = when (mode) {
            Mode.ECHO -> 4 to (if (n < 150) 4 else if (n < 600) 6 else 9)
            Mode.FLASH, Mode.COUNT -> 9 to (if (n < 300) 9 else if (n < 1200) 12 else if (n < 3000) 16 else 20)
            else -> min(minPointBlocks(n), min(maxPointBlocks(n), modeBlockCap(mode, n))) to min(maxPointBlocks(n), modeBlockCap(mode, n))
        }
        val sizes = Grid.sizes.filter { it in lo..max(lo, hi) }
        if (fresh) return sizes.first()
        val dd = d / 100.0
        val weights = sizes.mapIndexed { i, _ -> 1.0 + i * (0.5 + dd * 3.0) }
        var r = rng.nextDouble() * weights.sum()
        for ((i, w) in weights.withIndex()) { r -= w; if (r <= 0) return sizes[i] }
        return sizes.last()
    }

    private fun compatible(mod: Modifier, mode: Mode): Boolean = when (mod) {
        Modifier.MIRROR -> mode in setOf(Mode.NUMBER, Mode.LETTER, Mode.GLYPH, Mode.SUM, Mode.SHUFFLE)
        Modifier.NOGO -> mode.family == Family.POINT
        Modifier.MIXED -> mode in setOf(Mode.NUMBER, Mode.LETTER, Mode.SHUFFLE, Mode.SPIN)
        Modifier.DRIFT -> true
        Modifier.DUAL -> mode in setOf(Mode.NUMBER, Mode.LETTER, Mode.GLYPH, Mode.SHUFFLE, Mode.SPIN)
        Modifier.BLINK -> mode.family == Family.POINT
        Modifier.RESEAL -> mode in setOf(Mode.NUMBER, Mode.LETTER, Mode.GLYPH, Mode.SUM, Mode.COLOR)
    }

    private fun pickModifiers(mode: Mode, n: Int, d: Double, rng: Rng, freshMode: Boolean): Set<Modifier> {
        if (freshMode) return emptySet()
        val avail = Modifier.entries.filter { it.intro <= n && compatible(it, mode) }
        if (avail.isEmpty()) return emptySet()
        val out = LinkedHashSet<Modifier>()
        freshModifier(n)?.let { if (compatible(it, mode)) out += it }
        val dd = d / 100.0
        val want = when {
            dd < 0.25 -> if (rng.chance(0.45)) 1 else 0
            dd < 0.50 -> if (rng.chance(0.7)) 1 else 0
            dd < 0.75 -> 1 + if (rng.chance(0.45)) 1 else 0
            else -> 2 + if (rng.chance(0.4)) 1 else 0
        }
        val pool = rng.shuffled(avail)
        for (m in pool) { if (out.size >= max(want, out.size)) break; out += m }
        return out
    }

    /** Structure of one phase before timings are set. */
    private class Draft(
        val mode: Mode, var blocks: Int, var trials: Int, val mods: Set<Modifier>,
        val swaps: Int, val reshuffles: Int, val spins: Int, val reseals: Int,
        var seqLen: Int, val reverseRate: Double, val trapRate: Double,
        val n: Int, val d: Double, val seed: Long,
    )

    private fun draft(mode: Mode, n: Int, d: Double, rng: Rng, phaseShare: Double, fresh: Boolean): Draft {
        val dd = d / 100.0
        val blocks = pickBlocks(mode, n, d, rng, fresh)
        val mods = pickModifiers(mode, n, d, rng, fresh)
        val pointCues = ((8 + dd * 12) * phaseShare).roundToInt().coerceAtLeast(4)
        val rounds = ((4 + dd * 3) * phaseShare).roundToInt().coerceAtLeast(3)
        val seq = when (mode) {
            Mode.ECHO -> (3 + (dd * 6).roundToInt()).coerceAtMost(9)
            Mode.FLASH -> (3 + (dd * 6).roundToInt()).coerceAtMost((blocks * 0.45).toInt())
            Mode.COUNT -> (3 + (dd * 6).roundToInt()).coerceAtMost((blocks * 0.5).toInt())
            else -> 0
        }.let { if (fresh) max(3, it - 1) else it }
        val reseals = if (Modifier.RESEAL in mods) (1 + (dd * 2).toInt()).coerceAtMost(3) else 0
        return Draft(
            mode = mode, blocks = blocks, trials = if (mode.family == Family.POINT) pointCues else rounds, mods = mods,
            swaps = if (mode == Mode.SHUFFLE) (2 + (dd * 5).roundToInt()).let { if (fresh) 1 + (n - mode.intro) / 3 else it } else 0,
            reshuffles = if (mode == Mode.SHUFFLE) (dd * 3).toInt() else 0,
            spins = if (mode == Mode.SPIN) 1 + (dd * 3).toInt() else 0,
            reseals = reseals,
            seqLen = seq,
            reverseRate = if (mode == Mode.ECHO && n >= 400) 0.25 + 0.25 * dd else 0.0,
            trapRate = 0.10 + 0.20 * dd,
            n = n, d = d, seed = rng.nextLong(),
        )
    }

    /** Builds a phase from a draft, with all timings set by pressure [s] (0 = generous, 1 = human limit). */
    private fun build(dr: Draft, s: Double): PhaseSpec {
        val rng = Rng(dr.seed)
        val (cols, rows) = Grid.shape(dr.blocks)
        val nB = dr.blocks
        // Geometric steps feel even: each notch of pressure trims the same share of time.
        fun lerp(ease: Double, floor: Double) = (floor * Math.pow(ease / floor, 1.0 - s)).roundToInt()
        val mode = dr.mode
        if (mode.family == Family.SEQUENCE) {
            val k = dr.seqLen
            val mem = when (mode) {
                Mode.ECHO -> lerp(950.0, 380.0)
                Mode.FLASH -> lerp(600.0 + 220.0 * k, 300.0 + 90.0 * k)
                else -> lerp(1500.0 + 600.0 * k, 500.0 + 220.0 * k)
            }
            val cueMs = lerp(3200.0, 900.0)
            val rounds = (0 until dr.trials).map {
                when (mode) {
                    Mode.ECHO -> {
                        val seq = ArrayList<Int>()
                        while (seq.size < k) { val x = rng.nextInt(nB); if (seq.isEmpty() || seq.last() != x) seq += x }
                        Round(seq, reverse = rng.chance(dr.reverseRate))
                    }
                    else -> Round(rng.shuffled((0 until nB).toList()).take(k))
                }
            }
            return PhaseSpec(mode, cols, rows, emptyList(), mem, cueMs, rounds = rounds,
                modifiers = dr.mods.filter { it == Modifier.DRIFT }.toSet(), pressure = s)
        }
        // POINT family
        val labels = pointLabels(mode, nB, dr.mods, rng)
        val mem = lerp(2500.0 + 650.0 * nB, 1200.0 + 100.0 * nB)
        val swapMs = lerp(800.0, 220.0)
        val spinMs = lerp(1100.0, 450.0)
        val b = PointBuilder(mode, cols, rows, labels, rng)
        val il = ArrayList<Interlude>()
        val cues = dr.trials
        if (dr.swaps > 0) {
            il += Swaps(0, b.swapPairs(dr.swaps), swapMs)
            for (i in 1..dr.reshuffles) il += Swaps(cues * i / (dr.reshuffles + 1), b.swapPairs(max(1, dr.swaps / 2)), swapMs)
        }
        if (dr.spins > 0) {
            il += Spin(0, b.spinOp(), spinMs)
            for (i in 1 until dr.spins) il += Spin(cues * i / dr.spins, b.spinOp(), spinMs)
        }
        for (i in 1..dr.reseals) il += Reseal(cues * i / (dr.reseals + 1), b.relabel(labels), mem)
        il.sortBy { it.atCue }
        val mirrorRate = if (Modifier.MIRROR in dr.mods) 0.3 + 0.2 * dr.d / 100 else 0.0
        val nogoRate = if (Modifier.NOGO in dr.mods) 0.15 else 0.0
        val dualRate = if (Modifier.DUAL in dr.mods) 0.25 else 0.0
        val inkRate = if (mode == Mode.COLOR && dr.n >= 300) 0.25 + 0.15 * dr.d / 100 else 0.0
        val cueList = b.cues(cues, trapRate = dr.trapRate, mirrorRate = mirrorRate, nogoRate = nogoRate,
            dualRate = dualRate, inkRate = inkRate, sumOps = sumOps(dr.n), interludes = il)
        var extra = 0.0
        if (mode == Mode.SUM) extra += 900
        if (dualRate > 0) extra += 800
        if (mirrorRate > 0) extra += 300
        if (mode == Mode.COLOR) extra += 300
        val cueMs = lerp(5500.0 + 120.0 * nB + extra, 900.0 + 50.0 * nB + extra)
        return PhaseSpec(mode, cols, rows, labels, mem, cueMs, cues = cueList, interludes = il, modifiers = dr.mods,
            swapMs = if (dr.swaps > 0) swapMs else 0, pressure = s)
    }

    /** Highest pressure a level may use: 0.27 at level 11, the full range from level 600. */
    fun maxPressure(n: Int): Double = 0.25 + 0.75 * Math.pow(((n - 10).coerceAtLeast(0) / 590.0).coerceAtMost(1.0), 0.6)

    private fun sumOps(n: Int): String = when { n < 600 -> "+"; n < 1200 -> "+-"; else -> "+-x" }

    private fun pointLabels(mode: Mode, nB: Int, mods: Set<Modifier>, rng: Rng): List<Label> = when (mode) {
        Mode.LETTER -> if (Modifier.MIXED in mods) mixedLabels(nB, rng) else rng.shuffled((0 until nB).map { Label(LabelKind.LET, it) })
        Mode.GLYPH -> rng.shuffled((0 until 16).toList()).take(nB).map { Label(LabelKind.GLY, it) }
        Mode.COLOR -> rng.shuffled((0 until 8).toList()).take(nB).map { Label(LabelKind.COL, it) }
        else -> if (Modifier.MIXED in mods) mixedLabels(nB, rng) else rng.shuffled((1..nB).map(::num))
    }

    private fun mixedLabels(nB: Int, rng: Rng): List<Label> {
        val half = nB / 2
        val nums = (1..(nB - half)).map(::num)
        val lets = (0 until half).map { Label(LabelKind.LET, it) }
        return rng.shuffled(nums + lets)
    }

    /** Builds and tunes a whole level from its drafts. */
    private fun tune(n: Int, kind: LevelKind, realm: Int, drafts: List<Draft>, target: Double, tip: String?, seed: Long, lives: Int = 3): LevelSpec {
        fun make(s: Double) = LevelSpec(n, kind, realm, lives, guided = false, softTimer = false,
            phases = drafts.map { build(it, s) }, difficulty = Difficulty.score(n, kind), targetWin = target,
            predictedWin = 0.0, tip = tip, seed = seed)
        fun win(spec: LevelSpec) = PlayerModel.crowdWin(spec)

        // Too hard even at the gentlest timings: trim trials, then shrink boards, until it fits.
        var guard = 0
        while (win(make(0.0)) < target && guard++ < 40) {
            val big = drafts.maxBy { it.trials }
            if (big.trials > 4) { big.trials-- ; continue }
            val seq = drafts.filter { it.mode.family == Family.SEQUENCE && it.seqLen > 3 }.maxByOrNull { it.seqLen }
            if (seq != null) { seq.seqLen--; continue }
            val dr = drafts.filter { it.mode.family == Family.POINT || it.mode == Mode.ECHO || it.blocks > 9 }.maxByOrNull { it.blocks } ?: break
            val smaller = Grid.sizes.filter { it < dr.blocks }.lastOrNull() ?: break
            if (dr.mode.family == Family.SEQUENCE && smaller < 9 && dr.mode != Mode.ECHO) break
            if (dr.mode.family == Family.SEQUENCE) dr.seqLen = dr.seqLen.coerceAtMost((smaller * 0.5).toInt().coerceAtLeast(3))
            dr.blocks = smaller
        }
        // Early levels may not use the full pressure range, so the first timed vaults stay relaxed.
        val sMax = maxPressure(n)
        // Too easy even at the allowed pressure: add a few trials (never more than three).
        guard = 0
        while (win(make(sMax)) > target && guard++ < 3) drafts.minBy { it.trials }.trials++

        var lo = 0.0; var hi = sMax
        if (win(make(sMax)) > target) lo = sMax
        repeat(22) {
            val mid = (lo + hi) / 2
            if (win(make(mid)) > target) lo = mid else hi = mid
        }
        val spec = make(lo)
        return spec.copy(predictedWin = win(spec))
    }

    private fun forge(n: Int): LevelSpec {
        val rng = Rng(Rng.mix(SALT, n.toLong()))
        val kind = kindOf(n)
        val d = Difficulty.score(n, kind)
        val realm = Realms.forLevel(n)
        val target = Difficulty.targetWin(n, kind)
        val drafts: List<Draft>
        var tip: String? = null
        if (kind == LevelKind.NORMAL) {
            val mode = modeFor(n)
            val fresh = freshMode(n) == mode
            drafts = listOf(draft(mode, n, d, rng, 1.0, fresh))
            if (n == mode.intro) tip = "New vault: ${mode.title}. ${mode.howTo}"
            freshModifier(n)?.takeIf { n == it.intro && it in drafts[0].mods }?.let { tip = "New twist: ${it.title}. ${it.howTo}" }
            if (n == 11) tip = "From now on you have 3 hearts and a real timer. Answer before the ring runs out."
            if (n == 21) tip = "Six blocks now. Take your time to memorise."
            if (n == 51) tip = "Eight blocks. Look for little patterns to remember them."
        } else {
            val count = when { kind == LevelKind.GRAND -> 4; n < 100 -> 2; n < 1000 -> 3; else -> 3 + (n / 3000).coerceAtMost(1) }
            val share = when (count) { 2 -> 0.65; 3 -> 0.5; else -> 0.4 }
            drafts = bossModes(n, count, rng).map { draft(it, n, d, rng, share, false) }
            tip = if (kind == LevelKind.GRAND) "Grand Vault: four lock rings, one set of hearts." else "Boss vault: crack every lock ring."
        }
        return tune(n, kind, realm, drafts, target, tip, Rng.mix(SALT, n.toLong()))
    }

    // ------------------------------------------------------------------ arcade

    /** Today's Daily Vault: three rings at a difficulty a little above the player's progress. */
    fun daily(epochDay: Long, progress: Int): LevelSpec {
        val base = (progress + 5).coerceIn(15, 3000)
        val rng = Rng(Rng.mix(SALT + 99, epochDay))
        val d = Difficulty.score(base) + 4
        val drafts = bossModes(base, 3, rng).map { draft(it, base, d, rng, 0.5, false) }
        return tune(base, LevelKind.DAILY, (epochDay % Realms.all.size).toInt(), drafts,
            Difficulty.targetWin(base, LevelKind.DAILY), "Daily Vault: a new one every day. Keep your streak alive!",
            Rng.mix(SALT + 99, epochDay)).copy(number = 0)
    }

    /** Blitz: an endless-style run on growing boards with a speeding timer. Score is what counts. */
    fun blitz(seed: Long): LevelSpec {
        val rng = Rng(seed)
        val stages = listOf(4 to 30, 6 to 30, 9 to 40, 12 to 60)
        var cueMs = 2600
        val phases = stages.mapIndexed { si, (blocks, count) ->
            val (cols, rows) = Grid.shape(blocks)
            val labels = rng.shuffled((1..blocks).map(::num))
            val b = PointBuilder(Mode.NUMBER, cols, rows, labels, rng)
            val il = (1..(count - 1) / 15).map { Reseal(it * 15, b.relabel(labels), 1800 + 220 * blocks) }
            val cues = b.cues(count, trapRate = 0.18, interludes = il)
            val ph = PhaseSpec(Mode.NUMBER, cols, rows, labels, 1800 + 220 * blocks, cueMs, cues = cues, interludes = il)
            cueMs = max(900 + 50 * stages.getOrElse(si + 1) { stages.last() }.first, (cueMs * 0.9).toInt())
            ph
        }
        return LevelSpec(0, LevelKind.BLITZ, 0, 3, guided = false, softTimer = false, phases = phases,
            difficulty = 30.0, targetWin = 0.0, predictedWin = 0.0, tip = "Blitz: go as far as you can. The timer speeds up.", seed = seed)
    }

    /** Practice: any unlocked mode on any board, no timer, nothing to lose. */
    fun practice(mode: Mode, blocks: Int, seed: Long): LevelSpec {
        val rng = Rng(seed)
        val d = 20.0
        val size = when (mode) {
            Mode.COLOR -> blocks.coerceAtMost(8)
            Mode.FLASH, Mode.COUNT -> blocks.coerceAtLeast(9)
            Mode.ECHO -> blocks.coerceAtMost(9)
            else -> blocks
        }.let { b -> Grid.sizes.filter { it <= b }.lastOrNull() ?: 4 }
        val dr = Draft(mode, size, if (mode.family == Family.POINT) 12 else 5, emptySet(),
            swaps = if (mode == Mode.SHUFFLE) 3 else 0, reshuffles = 0, spins = if (mode == Mode.SPIN) 1 else 0, reseals = 0,
            seqLen = if (mode.family == Family.SEQUENCE) 4 else 0, reverseRate = 0.0, trapRate = 0.15, n = mode.intro + 20, d = d, seed = rng.nextLong())
        val ph = build(dr, 0.25).copy(cueMs = 0)
        return LevelSpec(0, LevelKind.PRACTICE, 0, GUIDED_LIVES, guided = true, softTimer = true, phases = listOf(ph),
            difficulty = d, targetWin = 1.0, predictedWin = 1.0, tip = "Practice: no timer, nothing to lose.", seed = seed)
    }
}

/** Generates labels, swaps, spins and cues for a POINT phase, tracking where every block is. */
internal class PointBuilder(val mode: Mode, val cols: Int, val rows: Int, start: List<Label>, val rng: Rng) {
    val n = cols * rows
    private val slotOf = IntArray(n) { it }
    private val idAt = IntArray(n) { it }
    private var labels = start.toMutableList()
    private var lastPair: Pair<Int, Int>? = null

    fun swapPairs(k: Int): List<Pair<Int, Int>> = (0 until k).map {
        var p: Pair<Int, Int>
        do {
            val a = rng.nextInt(n); var b = rng.nextInt(n - 1); if (b >= a) b++
            p = min(a, b) to max(a, b)
        } while (p == lastPair && n > 2)
        lastPair = p
        p
    }

    fun spinOp(): SpinOp {
        val ops = if (cols == rows) SpinOp.entries.toList() else listOf(SpinOp.CW180, SpinOp.FLIP_H, SpinOp.FLIP_V)
        return rng.pick(ops)
    }

    fun relabel(current: List<Label>): List<Label> {
        while (true) { val l = rng.shuffled(current); if (l != current || n < 2) return l }
    }

    private fun apply(il: Interlude) {
        when (il) {
            is Swaps -> for ((a, b) in il.pairs) {
                val ia = idAt[a]; val ib = idAt[b]
                idAt[a] = ib; idAt[b] = ia; slotOf[ib] = a; slotOf[ia] = b
            }
            is Spin -> {
                val newIdAt = IntArray(n)
                for (s in 0 until n) newIdAt[Grid.spin(s, cols, rows, il.op)] = idAt[s]
                for (s in 0 until n) { idAt[s] = newIdAt[s]; slotOf[newIdAt[s]] = s }
            }
            is Reseal -> labels = il.labels.toMutableList()
        }
    }

    private fun sumToken(v: Int, ops: String): String {
        val choices = ArrayList<String>()
        if ('+' in ops && v >= 2) { val a = rng.range(1, v - 1); choices += "$a+${v - a}" }
        if ('-' in ops) { val b = rng.range(1, 9); choices += "${v + b}-$b" }
        if ('x' in ops) {
            val f = (2..v / 2).filter { v % it == 0 && v / it >= 2 }
            if (f.isNotEmpty()) { val a = rng.pick(f); choices += "${a}x${v / a}" }
        }
        if (choices.isEmpty()) choices += if (v >= 2) "${v - 1}+1" else "2-1"
        return "s:" + rng.pick(choices)
    }

    fun cues(
        count: Int,
        trapRate: Double = 0.0,
        mirrorRate: Double = 0.0,
        nogoRate: Double = 0.0,
        dualRate: Double = 0.0,
        inkRate: Double = 0.0,
        sumOps: String = "+",
        interludes: List<Interlude> = emptyList(),
        trapAt: Set<Int> = emptySet(),
        avoidTraps: Boolean = false,
    ): List<Cue> {
        val byCue = interludes.groupBy { it.atCue }
        val out = ArrayList<Cue>(count)
        val bag = ArrayList<Int>()
        var last = -1
        fun nextTarget(): Int {
            if (bag.none { it != last }) bag += rng.shuffled((0 until n).toList())
            val i = bag.indexOfFirst { it != last }
            val t = bag.removeAt(i); last = t; return t
        }
        for (i in 0 until count) {
            byCue[i]?.forEach(::apply)
            val nogo = i > 0 && !(out.lastOrNull()?.nogo ?: false) && rng.chance(nogoRate)
            if (nogo) {
                val l = labels[rng.nextInt(n)]
                out += Cue(emptyList(), rng.nextInt(n), "x:" + l.token(), nogo = true)
                continue
            }
            val dual = rng.chance(dualRate) && n >= 4
            val t1 = nextTarget()
            val targets = if (dual) { var t2 = rng.nextInt(n); while (t2 == t1) t2 = rng.nextInt(n); listOf(t1, t2) } else listOf(t1)
            val mirror = rng.chance(mirrorRate)
            val home = slotOf[t1]
            val trap = when {
                i in trapAt -> true
                avoidTraps || dual -> false
                else -> rng.chance(trapRate)
            }
            val show = if (trap) home else { var s = rng.nextInt(n - 1); if (s >= home) s++; s }
            val token = when (mode) {
                Mode.COLOR -> {
                    val c = labels[t1].v
                    if (rng.chance(inkRate)) {
                        var w = rng.nextInt(8); while (w == c) w = rng.nextInt(8)
                        "i:$w:$c"
                    } else {
                        val boardColors = labels.map { it.v }.filter { it != c }
                        val ink = if (rng.chance(0.7) && boardColors.isNotEmpty()) rng.pick(boardColors)
                        else { var k = rng.nextInt(8); while (k == c) k = rng.nextInt(8); k }
                        "w:$c:$ink"
                    }
                }
                Mode.SUM -> sumToken(labels[t1].v, sumOps)
                else -> targets.joinToString("|") { labels[it].token() }
            }
            out += Cue(targets, show, token, mirror = mirror, trap = trap)
        }
        return out
    }
}
