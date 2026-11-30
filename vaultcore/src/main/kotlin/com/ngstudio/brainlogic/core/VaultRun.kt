package com.ngstudio.brainlogic.core

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * The game itself: plays a [LevelSpec] over time. The host calls [step] every frame and [tap] when a block is
 * touched; the run answers with [RunEvent]s (drained with [drain]) that the renderer turns into animation and
 * sound. Pure logic, no Android, so the same run is unit-tested, played by the autopilot and drawn by Godot.
 */
class VaultRun(val level: LevelSpec, private val seed: Long = level.seed) {

    enum class State { INTRO, REVEAL, MEMORIZE, SEAL, ACTION, CUE, FEEDBACK, SHOW, PREVIEW, INPUT, PHASE_CLEAR, WON, LOST }

    data class Stats(
        var hits: Int = 0,
        var misses: Int = 0,
        var timeouts: Int = 0,
        var bestCombo: Int = 0,
        var score: Int = 0,
        var reactionSum: Long = 0,
        var reactionCount: Int = 0,
        var fastestMs: Int = Int.MAX_VALUE,
        val perMode: MutableMap<Mode, IntArray> = mutableMapOf(),
    ) {
        val avgReactionMs: Int get() = if (reactionCount == 0) 0 else (reactionSum / reactionCount).toInt()
    }

    private sealed interface Action
    private data class SwapA(val a: Int, val b: Int, val ms: Int) : Action
    private data class SpinA(val op: SpinOp, val ms: Int) : Action
    private data class RevealA(val labels: List<Label>, val ms: Int) : Action

    private val events = ArrayList<String>()
    private val rng = Rng(seed xor 0x13579BDFL)

    var state = State.INTRO; private set
    private var left = 0.0
    var phaseIndex = 0; private set
    val phase: PhaseSpec get() = level.phases[phaseIndex]
    private var slotOf = IntArray(0)
    private var idAt = IntArray(0)
    private var labels: List<Label> = emptyList()
    private val pending = ArrayDeque<Action>()

    var cueIndex = 0; private set
    private var dualK = 0
    private var cueLeft = 0.0
    private var cueLimit = 0
    private var cueElapsed = 0.0
    private var hinted = false
    private var blinkLeft = 0.0
    private var phaseHits = 0

    private var roundIndex = 0
    private var inputPos = 0
    private val flashLeft = HashSet<Int>()
    private var countHidden = false
    private var echoStep = 0

    var lives = level.lives; private set
    var combo = 0; private set
    val stats = Stats()
    var revives = 0; private set
    var shieldArmed = false; private set
    private var freezeLeft = 0.0
    private var peekLeft = 0.0
    private var feedbackNext: () -> Unit = {}

    val finished: Boolean get() = state == State.WON || state == State.LOST
    val won: Boolean get() = state == State.WON
    val stars: Int get() = when { !won -> 0; stats.misses == 0 -> 3; stats.misses == 1 -> 2; else -> 1 }
    val timed: Boolean get() = cueLimit > 0
    /** 0..1 of cue (or per-tap) time left, for the HUD timer ring. 1 when untimed. */
    val timerFraction: Float get() = if (cueLimit <= 0) 1f else (cueLeft / cueLimit).toFloat().coerceIn(0f, 1f)
    val frozen: Boolean get() = freezeLeft > 0
    /** Combo multiplier, ×1 to ×5. */
    val multiplier: Int get() = 1 + min(combo, 20) / 5
    val trialsTotal: Int get() = level.trials
    var trialsDone = 0; private set

    fun start() {
        beginPhase()
    }

    fun drain(): List<String> { val out = ArrayList(events); events.clear(); return out }

    // ------------------------------------------------------------------ JSON helpers

    private fun q(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
    private fun arr(xs: List<Any>) = xs.joinToString(",", "[", "]") { if (it is String) q(it) else it.toString() }
    private fun emit(e: String, vararg kv: Pair<String, Any>) {
        val sb = StringBuilder("{\"e\":").append(q(e))
        for ((k, v) in kv) {
            sb.append(',').append(q(k)).append(':')
            when (v) {
                is String -> sb.append(q(v))
                is Boolean -> sb.append(if (v) 1 else 0)
                is List<*> -> sb.append(arr(v.filterNotNull()))
                else -> sb.append(v)
            }
        }
        events += sb.append('}').toString()
    }

    // ------------------------------------------------------------------ phases

    private fun beginPhase() {
        val ph = phase
        val n = ph.blocks
        slotOf = IntArray(n) { it }; idAt = IntArray(n) { it }
        labels = ph.labels
        cueIndex = 0; roundIndex = 0; phaseHits = 0
        firstSeal = true
        emit("phase", "i" to phaseIndex, "of" to level.phases.size, "mode" to ph.mode.key, "cols" to ph.cols, "rows" to ph.rows,
            "labels" to labels.map { it.token() }, "mods" to ph.modifiers.map { it.key }, "visible" to ph.labelsVisible,
            "kind" to level.kind.name.lowercase(), "realm" to level.realm, "guided" to level.guided)
        enter(State.INTRO, 750.0)
    }

    private fun enter(s: State, ms: Double) { state = s; left = ms }

    private fun afterIntro() {
        val ph = phase
        if (ph.mode.family == Family.SEQUENCE) { beginRound(); return }
        if (ph.labelsVisible) {
            emit("reveal", "labels" to labels.map { it.token() }, "slots" to slotOf.toList(), "ms" to 0, "keep" to true)
            firstSeal = false
            queueInterludes(0); runPending(); return
        }
        lastRevealMs = ph.memorizeMs
        emit("reveal", "labels" to labels.map { it.token() }, "slots" to slotOf.toList(), "ms" to ph.memorizeMs)
        enter(State.REVEAL, 450.0)
    }

    /** Player pressed GO during memorise: seal now, with a small bonus for the time saved. */
    fun goEarly() {
        if (state != State.MEMORIZE && state != State.REVEAL) return
        val bonus = (left / 100.0).toInt().coerceAtMost(60)
        stats.score += bonus
        seal()
    }

    private fun seal() {
        emit("seal")
        enter(State.SEAL, 620.0)
    }

    private fun queueInterludes(at: Int) {
        for (il in phase.interludes) if (il.atCue == at) when (il) {
            is Swaps -> il.pairs.forEach { (a, b) -> pending += SwapA(a, b, il.ms) }
            is Spin -> pending += SpinA(il.op, il.ms)
            is Reseal -> pending += RevealA(il.labels, il.memorizeMs)
        }
    }

    private fun runPending() {
        val a = pending.removeFirstOrNull()
        if (a == null) { beginCue(); return }
        when (a) {
            is SwapA -> {
                val ia = idAt[a.a]; val ib = idAt[a.b]
                idAt[a.a] = ib; idAt[a.b] = ia; slotOf[ib] = a.a; slotOf[ia] = a.b
                emit("swap", "a" to a.a, "b" to a.b, "ms" to a.ms)
                enter(State.ACTION, a.ms + 90.0)
            }
            is SpinA -> {
                val n = phase.blocks
                val nx = IntArray(n)
                for (s in 0 until n) nx[Grid.spin(s, phase.cols, phase.rows, a.op)] = idAt[s]
                for (s in 0 until n) { idAt[s] = nx[s]; slotOf[nx[s]] = s }
                emit("spin", "op" to a.op.key, "ms" to a.ms, "slots" to slotOf.toList())
                enter(State.ACTION, a.ms + 200.0)
            }
            is RevealA -> {
                labels = a.labels
                lastRevealMs = a.ms
                emit("reveal", "labels" to labels.map { it.token() }, "slots" to slotOf.toList(), "ms" to a.ms, "reseal" to true)
                enter(State.REVEAL, 450.0)
            }
        }
    }

    // ------------------------------------------------------------------ POINT cues

    private fun limitFor(base: Int): Int {
        if (base <= 0) return 0
        if (level.kind != LevelKind.BLITZ) return base
        val floor = 900 + 50 * phase.blocks
        return max(floor, (base * 0.97.pow(phaseHits / 4)).toInt())
    }

    private fun beginCue() {
        val c = phase.cues[cueIndex]
        dualK = 0; cueElapsed = 0.0; hinted = false
        cueLimit = limitFor(phase.cueMs).let { if (c.nogo) (it * 0.7).toInt().coerceAtLeast(1100) else it }
        if (c.nogo && cueLimit == 0) cueLimit = 2200
        cueLeft = cueLimit.toDouble()
        blinkLeft = 500.0 + rng.nextInt(400)
        emit("cue", "i" to cueIndex, "n" to phase.cues.size, "t" to c.token, "s" to c.showSlot, "ms" to cueLimit,
            "m" to c.mirror, "g" to c.nogo, "soft" to (level.softTimer && cueLimit > 0))
        state = State.CUE
    }

    private fun answerSlot(c: Cue, k: Int): Int {
        val home = slotOf[c.targets[k]]
        return if (c.mirror) Grid.mirrorH(home, phase.cols) else home
    }

    private fun countMode(hit: Boolean) {
        val a = stats.perMode.getOrPut(phase.mode) { IntArray(2) }
        if (hit) a[0]++
        a[1]++
    }

    private fun points(): Int {
        val bonus = when {
            cueLimit > 0 -> (50 * cueLeft / cueLimit).toInt()
            else -> (50 * (1.0 - cueElapsed / 3000.0)).toInt().coerceAtLeast(0)
        }
        return 100 * multiplier + bonus
    }

    private fun recordHit(reactionMs: Int) {
        combo++
        stats.bestCombo = max(stats.bestCombo, combo)
        stats.hits++; phaseHits++
        if (reactionMs > 0) {
            stats.reactionSum += reactionMs; stats.reactionCount++
            stats.fastestMs = min(stats.fastestMs, reactionMs)
        }
        countMode(true)
    }

    private fun cueCorrect(slot: Int, c: Cue) {
        recordHit(cueElapsed.toInt())
        val p = points(); stats.score += p
        val id = c.targets.lastOrNull() ?: -1
        emit("hit", "s" to slot, "c" to combo, "p" to p, "x" to multiplier, "part" to false, "id" to id,
            "t" to if (id >= 0) labels[id].token() else "")
        trialsDone++
        feedback(260.0) { nextCue() }
    }

    private fun lifeLost(): Boolean {
        if (level.guided) return false
        if (shieldArmed) { shieldArmed = false; emit("shield", "st" to "used"); return false }
        lives--
        return true
    }

    private fun cueMiss(slot: Int, correct: Int, reason: String) {
        combo = 0
        stats.misses++
        if (reason == "slow") stats.timeouts++
        if (level.guided && reason == "wrong") {
            emit("miss", "s" to slot, "ok" to correct, "l" to lives, "r" to reason, "g" to true)
            return   // the same cue stays until it is answered
        }
        countMode(false)
        lifeLost()
        emit("miss", "s" to slot, "ok" to correct, "l" to lives, "r" to reason, "g" to level.guided)
        trialsDone++
        feedback(760.0) { if (lives <= 0) lose() else nextCue() }
    }

    private fun nextCue() {
        cueIndex++
        if (cueIndex >= phase.cues.size) { phaseClear(); return }
        queueInterludes(cueIndex)
        runPending()
    }

    // ------------------------------------------------------------------ SEQUENCE rounds

    private fun beginRound() {
        val r = phase.rounds[roundIndex]
        inputPos = 0; echoStep = 0; countHidden = false
        flashLeft.clear()
        cueLimit = limitFor(phase.cueMs); cueLeft = cueLimit.toDouble(); cueElapsed = 0.0
        when (phase.mode) {
            Mode.ECHO -> { emit("round", "i" to roundIndex, "n" to phase.rounds.size, "rev" to r.reverse, "k" to r.slots.size); enter(State.SHOW, 650.0) }
            Mode.FLASH -> {
                emit("round", "i" to roundIndex, "n" to phase.rounds.size, "k" to r.slots.size)
                flashLeft += r.slots
                emit("flash", "slots" to r.slots, "ms" to phase.memorizeMs)
                enter(State.SHOW, phase.memorizeMs.toDouble())
            }
            else -> {
                emit("round", "i" to roundIndex, "n" to phase.rounds.size, "k" to r.slots.size)
                emit("count", "slots" to r.slots, "ms" to phase.memorizeMs)
                enter(State.PREVIEW, phase.memorizeMs.toDouble())
            }
        }
    }

    private fun startInput() {
        val r = phase.rounds[roundIndex]
        cueLimit = limitFor(phase.cueMs); cueLeft = cueLimit.toDouble(); cueElapsed = 0.0
        emit("input", "mode" to phase.mode.key, "rev" to r.reverse, "k" to r.slots.size, "ms" to cueLimit)
        state = State.INPUT
    }

    private fun expectedEcho(): Int {
        val r = phase.rounds[roundIndex]
        return if (r.reverse) r.slots[r.slots.size - 1 - inputPos] else r.slots[inputPos]
    }

    private fun roundTap(slot: Int) {
        val r = phase.rounds[roundIndex]
        val ok: Boolean
        when (phase.mode) {
            Mode.ECHO -> ok = slot == expectedEcho()
            Mode.FLASH -> ok = flashLeft.remove(slot)
            else -> {
                ok = slot == r.slots[inputPos]
                if (ok && !countHidden) { countHidden = true; emit("hide") }
            }
        }
        if (!ok) { roundMiss(slot, "wrong"); return }
        inputPos++
        val done = when (phase.mode) { Mode.FLASH -> flashLeft.isEmpty(); else -> inputPos >= r.slots.size }
        val tapTime = cueElapsed.toInt()
        cueLeft = cueLimit.toDouble(); cueElapsed = 0.0
        if (!done) {
            emit("hit", "s" to slot, "c" to combo, "p" to 0, "x" to multiplier, "part" to true, "id" to -1, "t" to "", "j" to inputPos)
            if (tapTime > 0) { stats.reactionSum += tapTime; stats.reactionCount++; stats.fastestMs = min(stats.fastestMs, tapTime) }
            return
        }
        recordHit(tapTime)
        val p = 60 * r.slots.size * multiplier / 2 + 40
        stats.score += p
        emit("hit", "s" to slot, "c" to combo, "p" to p, "x" to multiplier, "part" to false, "id" to -1, "t" to "", "j" to inputPos)
        trialsDone++
        feedback(420.0) { nextRound() }
    }

    private fun roundMiss(slot: Int, reason: String) {
        combo = 0
        stats.misses++
        if (reason == "slow") stats.timeouts++
        countMode(false)
        lifeLost()
        val r = phase.rounds[roundIndex]
        val remaining: List<Int> = when (phase.mode) {
            Mode.ECHO -> (inputPos until r.slots.size).map { if (r.reverse) r.slots[r.slots.size - 1 - it] else r.slots[it] }
            Mode.FLASH -> flashLeft.toList()
            else -> r.slots.drop(inputPos)
        }
        emit("miss", "s" to slot, "ok" to (remaining.firstOrNull() ?: -1), "l" to lives, "r" to reason, "g" to level.guided, "show" to remaining)
        trialsDone++
        feedback(1000.0) { if (lives <= 0) lose() else nextRound() }
    }

    private fun nextRound() {
        roundIndex++
        if (roundIndex >= phase.rounds.size) phaseClear() else beginRound()
    }

    // ------------------------------------------------------------------ end of phase / level

    private fun feedback(ms: Double, then: () -> Unit) {
        feedbackNext = then
        enter(State.FEEDBACK, ms)
    }

    private fun phaseClear() {
        emit("clear", "i" to phaseIndex, "last" to (phaseIndex == level.phases.size - 1))
        enter(State.PHASE_CLEAR, if (phaseIndex == level.phases.size - 1) 500.0 else 1300.0)
    }

    private fun lose() {
        state = State.LOST
        emit("lost", "score" to stats.score)
    }

    /** Second chance after losing: back in with [extraLives] hearts, once per level. */
    fun revive(extraLives: Int = 2): Boolean {
        if (state != State.LOST || revives > 0) return false
        revives++
        lives = extraLives
        emit("revive", "l" to lives)
        if (phase.mode.family == Family.POINT) feedback(500.0) { nextCue() } else feedback(500.0) { nextRound() }
        return true
    }

    // ------------------------------------------------------------------ power-ups

    fun armShield(): Boolean {
        if (shieldArmed || finished) return false
        shieldArmed = true
        emit("shield", "st" to "on")
        return true
    }

    /** Freeze the timer for 5 seconds. */
    fun freeze(): Boolean {
        if (finished || freezeLeft > 0 || !(state == State.CUE || state == State.INPUT) || cueLimit <= 0) return false
        freezeLeft = 5000.0
        emit("freeze", "on" to true)
        return true
    }

    /** Peek: flash every hidden symbol for 1.2 seconds (POINT cues only). */
    fun peek(): Boolean {
        if (state != State.CUE || peekLeft > 0 || phase.mode.family != Family.POINT || phase.labelsVisible) return false
        peekLeft = 1200.0
        emit("peek", "on" to true, "labels" to labels.map { it.token() }, "slots" to slotOf.toList())
        return true
    }

    // ------------------------------------------------------------------ input and time

    fun tap(slot: Int) {
        if (slot < 0 || slot >= phase.blocks) return
        when (state) {
            State.CUE -> {
                val c = phase.cues[cueIndex]
                if (c.nogo) { cueMiss(slot, -1, "nogo"); return }
                val want = answerSlot(c, dualK)
                if (slot != want) { cueMiss(slot, want, "wrong"); return }
                if (dualK + 1 < c.targets.size) {
                    dualK++
                    emit("hit", "s" to slot, "c" to combo, "p" to 0, "x" to multiplier, "part" to true, "id" to c.targets[dualK - 1],
                        "t" to labels[c.targets[dualK - 1]].token())
                    return
                }
                cueCorrect(slot, c)
            }
            State.INPUT -> roundTap(slot)
            State.PREVIEW -> {
                if (phase.mode == Mode.COUNT) { state = State.INPUT; cueLeft = cueLimit.toDouble(); roundTap(slot) }
            }
            else -> {}
        }
    }

    fun step(dtMs: Double) {
        if (finished) return
        var dt = dtMs.coerceIn(0.0, 100.0)
        if (peekLeft > 0) { peekLeft -= dt; if (peekLeft <= 0) emit("peek", "on" to false) }
        val counting = state == State.CUE || state == State.INPUT
        if (freezeLeft > 0 && counting) {
            freezeLeft -= dt
            if (freezeLeft <= 0) emit("freeze", "on" to false)
        }
        when (state) {
            State.INTRO -> { left -= dt; if (left <= 0) afterIntro() }
            State.REVEAL -> { left -= dt; if (left <= 0) enter(State.MEMORIZE, lastRevealMs.toDouble()) }
            State.MEMORIZE -> { left -= dt; if (left <= 0) seal() }
            State.SEAL -> {
                left -= dt
                if (left <= 0) {
                    if (firstSeal) { firstSeal = false; queueInterludes(0) }
                    runPending()
                }
            }
            State.ACTION -> { left -= dt; if (left <= 0) runPending() }
            State.CUE -> cueTick(dt)
            State.FEEDBACK -> { left -= dt; if (left <= 0) feedbackNext() }
            State.SHOW -> showTick(dt)
            State.PREVIEW -> { left -= dt; if (left <= 0) { if (!countHidden) { countHidden = true; emit("hide") }; startInput() } }
            State.INPUT -> {
                cueElapsed += dt
                if (cueLimit > 0 && freezeLeft <= 0) {
                    cueLeft -= dt
                    if (cueLeft <= 0) { if (level.softTimer) cueLeft = 0.0 else roundMiss(-1, "slow") }
                }
            }
            State.PHASE_CLEAR -> {
                left -= dt
                if (left <= 0) {
                    if (phaseIndex + 1 < level.phases.size) { phaseIndex++; beginPhase() }
                    else { state = State.WON; emit("won", "stars" to stars, "score" to stats.score) }
                }
            }
            else -> {}
        }
    }

    private var firstSeal = true
    private var lastRevealMs = 0

    private fun cueTick(dt: Double) {
        val c = phase.cues[cueIndex]
        cueElapsed += dt
        if (Modifier.BLINK in phase.modifiers) {
            blinkLeft -= dt
            if (blinkLeft <= 0) {
                blinkLeft = 650.0 + rng.nextInt(450)
                val s = rng.nextInt(phase.blocks)
                val fake = labels[rng.nextInt(labels.size)]
                emit("blink", "s" to s, "t" to fake.token())
            }
        }
        if (!hinted && phase.hintAfterMs > 0 && cueElapsed >= phase.hintAfterMs && !c.nogo) {
            hinted = true
            emit("hint", "s" to answerSlot(c, dualK))
        }
        if (cueLimit > 0 && freezeLeft <= 0) {
            cueLeft -= dt
            if (cueLeft <= 0) {
                when {
                    c.nogo -> {
                        recordHit(0); stats.score += 80
                        emit("held", "p" to 80, "c" to combo)
                        trialsDone++
                        feedback(220.0) { nextCue() }
                    }
                    level.softTimer -> cueLeft = 0.0
                    else -> cueMiss(-1, answerSlot(c, dualK), "slow")
                }
            }
        }
    }

    private fun showTick(dt: Double) {
        val r = phase.rounds[roundIndex]
        left -= dt
        if (left > 0) return
        when (phase.mode) {
            Mode.ECHO -> {
                if (echoStep < r.slots.size) {
                    emit("echo", "s" to r.slots[echoStep], "j" to echoStep, "n" to r.slots.size, "ms" to phase.memorizeMs)
                    echoStep++
                    left = phase.memorizeMs.toDouble()
                } else startInput()
            }
            else -> { emit("hide"); startInput() }
        }
    }

    // ------------------------------------------------------------------ autopilot (QA) helpers

    /** The slot a perfect player would tap now, or null when the right move is to wait. */
    fun botAnswer(): Int? = when (state) {
        State.CUE -> phase.cues[cueIndex].let { if (it.nogo) null else answerSlot(it, dualK) }
        State.INPUT, State.PREVIEW -> {
            val r = phase.rounds[roundIndex]
            when (phase.mode) {
                Mode.ECHO -> if (state == State.INPUT) expectedEcho() else null
                Mode.FLASH -> if (state == State.INPUT) flashLeft.firstOrNull() else null
                else -> r.slots.getOrNull(inputPos)
            }
        }
        else -> null
    }

    /** A wrong slot for the current prompt (used by the "bad player" QA bot). */
    fun botWrong(): Int? = botAnswer()?.let { (it + 1) % phase.blocks }
}
