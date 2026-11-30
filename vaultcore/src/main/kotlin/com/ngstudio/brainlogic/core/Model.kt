package com.ngstudio.brainlogic.core

/** POINT modes: memorise labels, then tap a label's home block. SEQUENCE modes: watch a pattern, then repeat it. */
enum class Family { POINT, SEQUENCE }

enum class Skill(val title: String) {
    MEMORY("Memory"), FOCUS("Focus"), SPEED("Speed"), TRACKING("Tracking"), LOGIC("Logic")
}

enum class Mode(
    val key: String,
    val title: String,
    val family: Family,
    val skill: Skill,
    /** First level where this mode appears. */
    val intro: Int,
    val howTo: String,
) {
    NUMBER("number", "Number Lock", Family.POINT, Skill.MEMORY, 1,
        "Remember each block's number. When a number appears, tap the block it belongs to, not the block it appears in."),
    LETTER("letter", "Letter Lock", Family.POINT, Skill.MEMORY, 31,
        "Same rule with letters. Find each letter's home block."),
    ECHO("echo", "Echo", Family.SEQUENCE, Skill.MEMORY, 41,
        "Blocks pulse in a sequence. Repeat it in the same order. REVERSE means play it backwards."),
    SHUFFLE("shuffle", "Shuffle", Family.POINT, Skill.TRACKING, 61,
        "After the vault seals, blocks swap places. Track them, then tap where each symbol went."),
    FLASH("flash", "Flash Grid", Family.SEQUENCE, Skill.MEMORY, 81,
        "Some blocks flash at once. Tap every block that lit up."),
    GLYPH("glyph", "Glyph Lock", Family.POINT, Skill.FOCUS, 101,
        "Each block hides a glyph. When a glyph appears, tap its home block."),
    COUNT("count", "Count Up", Family.SEQUENCE, Skill.SPEED, 121,
        "Numbers appear across the grid. Tap them from lowest to highest. They hide after your first tap."),
    SPIN("spin", "Spin", Family.POINT, Skill.LOGIC, 151,
        "After the vault seals, the board turns or flips. Tap where the symbol is now."),
    COLOR("color", "Color Clash", Family.POINT, Skill.FOCUS, 201,
        "A color word appears in the wrong ink. Tap the block of the WORD. If the cue says INK, tap the ink color."),
    SUM("sum", "Sum Lock", Family.POINT, Skill.LOGIC, 251,
        "Solve the sum, then tap the block that holds the answer.");

    companion object {
        fun byKey(key: String): Mode? = entries.firstOrNull { it.key == key }
        /** Modes in the order players meet them. */
        val byIntro: List<Mode> = entries.sortedBy { it.intro }
    }
}

enum class Modifier(val key: String, val title: String, val intro: Int, val howTo: String) {
    MIRROR("mirror", "Mirror Rule", 301, "When MIRROR shows, tap the block opposite the home block, across the middle line."),
    NOGO("nogo", "No-Go", 501, "A red crossed cue means hold. Don't tap until it fades."),
    MIXED("mixed", "Mixed Labels", 701, "Numbers and letters share one vault."),
    DRIFT("drift", "Drift", 1001, "The sealed blocks float around. Keep your eyes on them."),
    DUAL("dual", "Dual Cue", 1301, "Two symbols appear together. Tap both home blocks, left symbol first."),
    BLINK("blink", "Blink", 2001, "Sealed blocks flash fake symbols. Trust your memory."),
    RESEAL("reseal", "Re-seal", 401, "Mid-vault the symbols change. Memorise the new layout.");

    companion object { fun byKey(key: String): Modifier? = entries.firstOrNull { it.key == key } }
}

enum class LabelKind(val code: Char) { NUM('n'), LET('l'), GLY('g'), COL('c') }

/** What a block hides. NUM 1..n, LET 0 = 'A', GLY glyph index, COL color index. */
data class Label(val kind: LabelKind, val v: Int) {
    fun token(): String = "${kind.code}:$v"
    fun text(): String = when (kind) {
        LabelKind.NUM -> v.toString()
        LabelKind.LET -> ('A' + v).toString()
        LabelKind.GLY -> Glyphs.names[v]
        LabelKind.COL -> Palette.colorNames[v]
    }
}

/**
 * One prompt in a POINT phase.
 * [targets] are block ids to tap in order (two for a dual cue, none for a no-go cue).
 * [token] tells the renderer what to draw: "n:3", "l:4", "g:7", "w:2:5" (word 2 in ink 5, tap the word),
 * "i:2:5" (tap the ink), "s:2+1" (a sum), "x:n:3" (no-go), dual cues join two tokens with "|".
 */
data class Cue(
    val targets: List<Int>,
    val showSlot: Int,
    val token: String,
    val mirror: Boolean = false,
    val nogo: Boolean = false,
    val trap: Boolean = false,
)

enum class SpinOp(val key: String) { CW90("cw90"), CW180("cw180"), CW270("cw270"), FLIP_H("fliph"), FLIP_V("flipv") }

/** Something that happens between cues: swaps, a spin or a re-seal with new labels. */
sealed interface Interlude { val atCue: Int }
data class Swaps(override val atCue: Int, val pairs: List<Pair<Int, Int>>, val ms: Int) : Interlude
data class Spin(override val atCue: Int, val op: SpinOp, val ms: Int) : Interlude
data class Reseal(override val atCue: Int, val labels: List<Label>, val memorizeMs: Int) : Interlude

/** One round of a SEQUENCE phase: ECHO order, FLASH lit set, or COUNT slot of each number (index 0 = number 1). */
data class Round(val slots: List<Int>, val reverse: Boolean = false)

data class PhaseSpec(
    val mode: Mode,
    val cols: Int,
    val rows: Int,
    /** Label of each block id at the start (POINT). Block id i starts in slot i. */
    val labels: List<Label>,
    /** POINT: memorise time. ECHO: time per step. FLASH: lit time. COUNT: longest preview before numbers hide. */
    val memorizeMs: Int,
    /** Time limit per cue or per tap. 0 means no limit. */
    val cueMs: Int,
    val cues: List<Cue> = emptyList(),
    val rounds: List<Round> = emptyList(),
    val interludes: List<Interlude> = emptyList(),
    val modifiers: Set<Modifier> = emptySet(),
    /** Level 1 only: labels never hide. */
    val labelsVisible: Boolean = false,
    /** Guided levels: show a hint glow on the answer after this idle time (0 = never). */
    val hintAfterMs: Int = 0,
    /** For the audit: swap speed, sequence length and the tuner's pressure. */
    val swapMs: Int = 0,
    val pressure: Double = 0.0,
) {
    val blocks: Int get() = cols * rows
    val trials: Int get() = if (mode.family == Family.POINT) cues.size else rounds.size
}

enum class LevelKind { NORMAL, BOSS, GRAND, DAILY, BLITZ, PRACTICE }

data class LevelSpec(
    val number: Int,
    val kind: LevelKind,
    val realm: Int,
    val lives: Int,
    /** Levels 1–10: mistakes cost stars, never the level. */
    val guided: Boolean,
    /** Timer is shown for the speed bonus only and never fails you. */
    val softTimer: Boolean,
    val phases: List<PhaseSpec>,
    /** Difficulty score 0–100 (see [Difficulty.score]). */
    val difficulty: Double,
    /** Win rate the tuner aimed at for the average player model. */
    val targetWin: Double,
    /** Win rate the model predicts for the average player after tuning. */
    val predictedWin: Double,
    val tip: String? = null,
    val seed: Long = 0,
) {
    val isBoss: Boolean get() = kind == LevelKind.BOSS || kind == LevelKind.GRAND
    val trials: Int get() = phases.sumOf { it.trials }
    val modes: List<Mode> get() = phases.map { it.mode }.distinct()
}

/** Board geometry helpers. Slot s = row * cols + col. */
object Grid {
    /** Portrait-friendly shape for each supported block count. */
    fun shape(blocks: Int): Pair<Int, Int> = when (blocks) {
        4 -> 2 to 2
        6 -> 2 to 3
        8 -> 2 to 4
        9 -> 3 to 3
        12 -> 3 to 4
        16 -> 4 to 4
        20 -> 4 to 5
        else -> error("unsupported block count $blocks")
    }

    val sizes = listOf(4, 6, 8, 9, 12, 16, 20)

    fun mirrorH(slot: Int, cols: Int): Int {
        val r = slot / cols; val c = slot % cols
        return r * cols + (cols - 1 - c)
    }

    /** Where a block at [slot] ends up after [op]. 90° turns need a square board. */
    fun spin(slot: Int, cols: Int, rows: Int, op: SpinOp): Int {
        val x = slot % cols; val y = slot / cols
        return when (op) {
            SpinOp.CW90 -> { require(cols == rows); y.let { (cols - 1 - it) } + x * cols }
            SpinOp.CW180 -> (rows - 1 - y) * cols + (cols - 1 - x)
            SpinOp.CW270 -> { require(cols == rows); (cols - 1 - x) * cols + y }
            SpinOp.FLIP_H -> y * cols + (cols - 1 - x)
            SpinOp.FLIP_V -> (rows - 1 - y) * cols + x
        }
    }
}
