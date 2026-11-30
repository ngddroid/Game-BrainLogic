package com.ngstudio.brainlogic.game

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ngstudio.brainlogic.audio.Music
import com.ngstudio.brainlogic.audio.Sound
import com.ngstudio.brainlogic.core.Family
import com.ngstudio.brainlogic.core.LevelForge
import com.ngstudio.brainlogic.core.LevelKind
import com.ngstudio.brainlogic.core.LevelSpec
import com.ngstudio.brainlogic.core.Mode
import com.ngstudio.brainlogic.core.VaultRun
import com.ngstudio.brainlogic.data.Save
import org.json.JSONObject

/** What the player asked to play. */
sealed class GameRequest {
    data class Level(val n: Int) : GameRequest()
    data object Daily : GameRequest()
    data object Blitz : GameRequest()
    data class Practice(val mode: Mode, val blocks: Int) : GameRequest()

    fun spec(): LevelSpec = when (this) {
        is Level -> LevelForge.level(n)
        Daily -> LevelForge.daily(Save.today(), Save.nextLevel)
        Blitz -> LevelForge.blitz(System.nanoTime())
        is Practice -> LevelForge.practice(mode, blocks, System.nanoTime())
    }
}

/** Live numbers for the Compose HUD. */
data class Hud(
    val lives: Int = 3,
    val maxLives: Int = 3,
    val score: Int = 0,
    val combo: Int = 0,
    val multiplier: Int = 1,
    val timer: Float = 1f,
    val timed: Boolean = false,
    val frozen: Boolean = false,
    val shield: Boolean = false,
    val memorizing: Boolean = false,
    val phase: Int = 0,
    val phases: Int = 1,
    val done: Int = 0,
    val total: Int = 1,
    val pointMode: Boolean = true,
)

data class Outcome(
    val won: Boolean,
    val stars: Int,
    val score: Int,
    val coins: Int,
    val firstClear: Boolean,
    val bestCombo: Int,
    val avgReactionMs: Int,
    val chest: Boolean,
    val streak: Int = 0,
    val canRevive: Boolean = false,
)

/**
 * One vault being played. Godot calls [frame] every rendered frame (its render thread) and [tap] on touch;
 * Compose calls the power-ups. All access to the [VaultRun] goes through [lock].
 */
class GameSession(val request: GameRequest, extraHeart: Boolean, shieldFirst: Boolean) {
    val spec: LevelSpec = request.spec().let { if (extraHeart && !it.guided) it.copy(lives = it.lives + 1) else it }
    val run = VaultRun(spec)
    private val lock = Any()
    private val main = Handler(Looper.getMainLooper())
    private var started = false
    /** Set when Godot confirms the board for this vault is configured; the run waits for it. */
    @Volatile var boardReady = false
    val token: String = "s" + System.nanoTime()
    private var shieldPending = shieldFirst
    private var botWait = 0.0
    private var sinceEnd = 0.0
    private var resultShown = false
    private var cinematicDone = false

    /** Written on Godot's render thread, read by Compose (snapshot state is thread-safe for this). */
    var hud by mutableStateOf(Hud(lives = spec.lives, maxLives = spec.lives, phases = spec.phases.size, total = spec.trials)); private set

    var outcome by mutableStateOf<Outcome?>(null); private set
    var paused by mutableStateOf(false); private set
    val title: String = when (request) {
        is GameRequest.Level -> "VAULT ${request.n}"
        GameRequest.Daily -> "DAILY VAULT"
        GameRequest.Blitz -> "BLITZ"
        is GameRequest.Practice -> "PRACTICE"
    }
    val isBoss: Boolean get() = spec.isBoss

    // ------------------------------------------------------------------ called by Godot (render thread)

    fun frame(deltaMs: Double): String {
        val out: List<String>
        if (!boardReady) return ""
        synchronized(lock) {
            if (!started) {
                started = true
                run.start()
                if (shieldPending) { run.armShield(); shieldPending = false }
            }
            if (!paused && outcome == null) {
                run.step(deltaMs)
                autopilot(deltaMs)
            }
            if (run.finished && !resultShown) {
                sinceEnd += deltaMs
                val wait = if (run.won) 3600.0 else 1500.0
                if (cinematicDone || sinceEnd > wait) { resultShown = true; main.post { finish() } }
            }
            out = run.drain()
            publish()
        }
        if (out.isEmpty()) return ""
        out.forEach(::sounds)
        return out.joinToString(",", "[", "]")
    }

    fun state(): FloatArray = synchronized(lock) {
        floatArrayOf(run.timerFraction, if (run.frozen) 1f else 0f, run.combo.toFloat(), run.multiplier.toFloat(), run.lives.toFloat())
    }

    fun tap(slot: Int) {
        if (paused || outcome != null) return
        synchronized(lock) { run.tap(slot) }
    }

    fun onGodotEvent(name: String) {
        if (name == "board_ready") { boardReady = true; return }
        if (name == "door_done" || name == "lost_done") synchronized(lock) { cinematicDone = true }
    }

    private fun autopilot(dt: Double) {
        if (!Save.debugAutopilot) return
        if (run.state != VaultRun.State.CUE && run.state != VaultRun.State.INPUT && run.state != VaultRun.State.MEMORIZE && run.state != VaultRun.State.PREVIEW) { botWait = 0.0; return }
        botWait += dt
        if (run.state == VaultRun.State.MEMORIZE && botWait > 700) { run.goEarly(); botWait = 0.0; return }
        val target = 380.0 + (spec.number % 7) * 25
        if (botWait < target) return
        (if (Save.debugBadPilot) run.botWrong() else run.botAnswer())?.let { run.tap(it); botWait = 0.0 }
    }

    private fun publish() {
        val ph = run.phase
        val h = Hud(
            lives = run.lives, maxLives = maxOf(spec.lives, run.lives), score = run.stats.score, combo = run.combo,
            multiplier = run.multiplier, timer = run.timerFraction, timed = run.timed, frozen = run.frozen, shield = run.shieldArmed,
            memorizing = run.state == VaultRun.State.MEMORIZE || run.state == VaultRun.State.REVEAL,
            phase = run.phaseIndex, phases = spec.phases.size, done = run.trialsDone, total = spec.trials,
            pointMode = ph.mode.family == Family.POINT && !ph.labelsVisible,
        )
        if (h != hud) hud = h
        Music.intensity = (run.combo / 12f).coerceIn(0f, 1f)
    }

    /** Sound and haptics for each event (render thread; SoundPool and Vibrator are thread-safe). */
    private fun sounds(json: String) {
        val e = try { JSONObject(json) } catch (_: Exception) { return }
        when (e.optString("e")) {
            "phase" -> Sound.play(if (e.optInt("i") == 0) "sfx_level_start" else "sfx_unlock", 0.8f)
            "reveal" -> Sound.play("sfx_reveal", 0.7f)
            "seal" -> { Sound.play("sfx_seal"); Sound.haptic(Sound.Buzz.CLICK) }
            "swap" -> Sound.play("sfx_swap", 0.8f)
            "spin" -> Sound.play("sfx_spin", 0.9f)
            "cue", "input" -> Sound.play("sfx_cue", 0.55f)
            "hit" -> if (e.optInt("part") == 1) Sound.play("sfx_hit_${e.optInt("j", 1).coerceAtLeast(1) % 8}", 0.7f)
                else { Sound.hitNote(e.optInt("c", 1)); Sound.haptic(Sound.Buzz.TICK); if (e.optInt("c") % 10 == 0 && e.optInt("c") > 0) Sound.play("sfx_reward", 0.6f) }
            "miss" -> { Sound.play(if (e.optString("r") == "slow") "sfx_slow" else "sfx_miss"); Sound.haptic(Sound.Buzz.HEAVY) }
            "held" -> Sound.play("sfx_hold")
            "echo" -> Sound.play("sfx_hit_${e.optInt("s") % 8}", 0.85f)
            "flash", "count" -> Sound.play("sfx_reveal", 0.8f)
            "hide" -> Sound.play("sfx_seal", 0.6f)
            "shield" -> Sound.play("sfx_shield")
            "freeze" -> if (e.optInt("on") == 1) Sound.play("sfx_freeze")
            "peek" -> if (e.optInt("on") == 1) Sound.play("sfx_peek")
            "hint" -> Sound.play("sfx_countdown", 0.5f)
            "clear" -> if (e.optInt("last") == 0) { Sound.play("sfx_ring_crack"); Sound.haptic(Sound.Buzz.DOUBLE) }
            "won" -> {
                Music.duck(true)
                Sound.play("stinger_win", 0.9f)
                Sound.haptic(Sound.Buzz.SUCCESS)
                main.postDelayed({ Sound.play("sfx_door_spin") }, 1100)
                main.postDelayed({ Sound.play("sfx_door_bolts"); Sound.haptic(Sound.Buzz.HEAVY) }, 1950)
                main.postDelayed({ Sound.play("sfx_door_open") }, 2500)
            }
            "lost" -> { Music.duck(true); Sound.play("sfx_lose"); Sound.play("stinger_lose", 0.8f); Sound.haptic(Sound.Buzz.HEAVY) }
            "revive" -> { Music.duck(false); Sound.play("sfx_unlock") }
        }
    }

    // ------------------------------------------------------------------ called by Compose (main thread)

    fun goEarly() = synchronized(lock) { run.goEarly() }

    fun usePower(id: String): Boolean {
        if (Save.powerCount(id) <= 0) return false
        val ok = synchronized(lock) {
            when (id) { "peek" -> run.peek(); "freeze" -> run.freeze(); "shield" -> run.armShield(); else -> false }
        }
        if (ok) Save.usePower(id)
        return ok
    }

    fun pauseGame(p: Boolean) {
        paused = p
        Music.duck(p)
    }

    /** Second chance: pay coins (or an ad, debug) and continue with two hearts. */
    fun revive(): Boolean {
        val ok = synchronized(lock) { run.revive(2) }
        if (ok) {
            outcome = null
            resultShown = false; cinematicDone = false; sinceEnd = 0.0
            Music.duck(false)
        }
        return ok
    }

    private fun finish() {
        val s = run.stats
        Save.recordRun(s.hits, s.misses, s.bestCombo, s.reactionSum, s.reactionCount, s.fastestMs, s.perMode)
        val won = run.won
        var coins = 0; var first = false; var chest = false; var streak = 0
        if (won) when (request) {
            is GameRequest.Level -> {
                val r = Save.recordClear(request.n, spec.kind, run.stars, spec.modes)
                coins = r.coins; first = r.firstClear; chest = r.chest
            }
            GameRequest.Daily -> { val r = Save.recordDaily(); coins = r.coins; streak = r.streak }
            GameRequest.Blitz -> coins = Save.recordBlitz(s.score)
            is GameRequest.Practice -> {}
        } else if (request == GameRequest.Blitz) coins = Save.recordBlitz(s.score)
        outcome = Outcome(won, run.stars, s.score, coins, first, s.bestCombo, s.avgReactionMs, chest, streak,
            canRevive = !won && run.revives == 0)
        if (won) main.postDelayed({ Music.duck(false) }, 1500)
    }

    val isPractice get() = request is GameRequest.Practice
    val levelKind: LevelKind get() = spec.kind
}
