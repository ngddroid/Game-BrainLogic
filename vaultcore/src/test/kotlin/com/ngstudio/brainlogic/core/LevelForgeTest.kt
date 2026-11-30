package com.ngstudio.brainlogic.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Builds all 10,000 levels and proves they are fair (docs/MASTER_SCRIPT.md §4.4):
 * valid structure, human-possible timings, a strictly rising curve, and win rates inside their bands.
 * Writes build/levels_audit.csv with one row per level.
 */
class LevelForgeTest {

    private fun floorCue(ph: PhaseSpec) = if (ph.mode.family == Family.POINT) 900 + 50 * ph.blocks else 900

    private fun validate(spec: LevelSpec): List<String> {
        val bad = ArrayList<String>()
        val n = spec.number
        if (spec.phases.isEmpty()) bad += "L$n no phases"
        for ((pi, ph) in spec.phases.withIndex()) {
            val tag = "L$n p$pi ${ph.mode}"
            if (ph.blocks !in Grid.sizes) bad += "$tag bad board ${ph.blocks}"
            if (ph.trials < 3 && !spec.guided) bad += "$tag only ${ph.trials} trials"
            if (!spec.guided && ph.cueMs > 0 && ph.cueMs < floorCue(ph)) bad += "$tag cue ${ph.cueMs} ms below human floor"
            if (ph.mode.family == Family.POINT) {
                if (ph.labels.size != ph.blocks) bad += "$tag labels ${ph.labels.size} != blocks ${ph.blocks}"
                if (ph.labels.distinct().size != ph.labels.size) bad += "$tag duplicate labels"
                if (!ph.labelsVisible && !spec.guided && ph.memorizeMs < 1200 + 100 * ph.blocks - 1) bad += "$tag memorise ${ph.memorizeMs} below floor"
                var run = 0; var last = -1
                for (c in ph.cues) {
                    if (c.showSlot !in 0 until ph.blocks) bad += "$tag cue slot ${c.showSlot}"
                    c.targets.forEach { if (it !in 0 until ph.blocks) bad += "$tag target $it" }
                    if (!c.nogo && c.targets.isEmpty()) bad += "$tag empty cue"
                    if (c.nogo) continue
                    val t = c.targets.first()
                    run = if (t == last) run + 1 else 1; last = t
                    if (run >= 4) bad += "$tag same target 4 times in a row"
                }
                ph.interludes.forEach { il ->
                    if (il.atCue !in 0 until ph.cues.size) bad += "$tag interlude at ${il.atCue}"
                    if (il is Swaps && il.ms < 220) bad += "$tag swaps too fast ${il.ms}"
                    if (il is Spin && (il.op == SpinOp.CW90 || il.op == SpinOp.CW270) && ph.cols != ph.rows) bad += "$tag 90° spin on non-square"
                }
            } else {
                for (r in ph.rounds) {
                    if (r.slots.any { it !in 0 until ph.blocks }) bad += "$tag round slot out of range"
                    if (ph.mode != Mode.ECHO && r.slots.distinct().size != r.slots.size) bad += "$tag repeated slot"
                    if (ph.mode == Mode.ECHO && r.slots.zipWithNext().any { (a, b) -> a == b }) bad += "$tag echo repeats a block"
                    if (r.slots.size > 10) bad += "$tag sequence too long"
                }
            }
        }
        return bad
    }

    @Test
    fun tutorialLevelsCannotBeLost() {
        for (n in 1..10) {
            val l = LevelForge.level(n)
            assertTrue("L$n guided", l.guided)
            assertEquals(1.0, PlayerModel.winProbability(Players.NOVICE, l), 1e-9)
        }
        assertTrue("L1 keeps labels visible", LevelForge.level(1).phases[0].labelsVisible)
        assertEquals(LevelKind.BOSS, LevelForge.level(10).kind)
        assertEquals(2, LevelForge.level(10).phases.size)
    }

    @Test
    fun deterministic() {
        for (n in listOf(1, 11, 57, 400, 2501, 9999, 10000)) {
            assertEquals("L$n", LevelForge.level(n).toString(), LevelForge.level(n).toString())
        }
    }

    @Test
    fun difficultyCurveIsStrict() {
        for (n in 1 until Difficulty.MAX_LEVEL) {
            assertTrue("score $n", Difficulty.score(n + 1) > Difficulty.score(n))
            if (n >= 11) assertTrue("target $n", Difficulty.baseTargetWin(n + 1) < Difficulty.baseTargetWin(n))
        }
    }

    @Test
    fun allTenThousandLevels() {
        val t0 = System.currentTimeMillis()
        val out = File(System.getProperty("audit.out") ?: "build/levels_audit.csv")
        out.parentFile?.mkdirs()
        val problems = ArrayList<String>()
        val sb = StringBuilder("level,kind,realm,modes,boards,trials,lives,memMs,cueMs,swapMs,mods,pressure,difficulty,target,avgWin,novice,skilled\n")
        var below = 0; var above = 0
        val modeCount = HashMap<Mode, Int>()
        val boardCount = HashMap<Int, Int>()
        for (n in 1..Difficulty.MAX_LEVEL) {
            val l = LevelForge.level(n)
            problems += validate(l)
            val avg = PlayerModel.crowdWin(l)
            val nov = PlayerModel.winProbability(Players.NOVICE, l)
            val sk = PlayerModel.winProbability(Players.SKILLED, l)
            if (!l.guided) {
                if (avg < Difficulty.minWin(n, l.kind)) { below++; if (below < 30) problems += "L$n average win ${"%.3f".format(avg)} < ${"%.3f".format(Difficulty.minWin(n, l.kind))}" }
                if (avg > l.targetWin + 0.06) { above++; if (n > 600) problems += "L$n average win ${"%.3f".format(avg)} far above target ${"%.3f".format(l.targetWin)}" }
                if (sk < Difficulty.SKILLED_FLOOR) problems += "L$n skilled win ${"%.3f".format(sk)}"
            }
            l.phases.forEach { modeCount.merge(it.mode, 1, Int::plus); boardCount.merge(it.blocks, 1, Int::plus) }
            sb.append(n).append(',').append(l.kind).append(',').append(l.realm).append(',')
                .append(l.phases.joinToString("+") { it.mode.key }).append(',')
                .append(l.phases.joinToString("+") { "${it.cols}x${it.rows}" }).append(',')
                .append(l.trials).append(',').append(l.lives).append(',')
                .append(l.phases.joinToString("+") { it.memorizeMs.toString() }).append(',')
                .append(l.phases.joinToString("+") { it.cueMs.toString() }).append(',')
                .append(l.phases.joinToString("+") { it.swapMs.toString() }).append(',')
                .append(l.phases.flatMap { it.modifiers }.distinct().joinToString("+") { it.key }).append(',')
                .append("%.3f".format(l.phases.maxOf { it.pressure })).append(',')
                .append("%.1f".format(l.difficulty)).append(',').append("%.3f".format(l.targetWin)).append(',')
                .append("%.3f".format(avg)).append(',').append("%.3f".format(nov)).append(',').append("%.3f".format(sk)).append('\n')
        }
        out.writeText(sb.toString())
        println("forge: 10,000 levels in ${System.currentTimeMillis() - t0} ms; below band $below, easier than band $above")
        println("modes: " + modeCount.entries.sortedBy { it.key.ordinal }.joinToString { "${it.key.key}=${it.value}" })
        println("boards: " + boardCount.entries.sortedBy { it.key }.joinToString { "${it.key}=${it.value}" })
        println("audit -> ${out.absolutePath}")
        assertTrue(problems.take(40).joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun everyModeAndModifierAppears() {
        val modes = HashSet<Mode>(); val mods = HashSet<Modifier>()
        for (n in 1..3000) LevelForge.level(n).phases.forEach { modes += it.mode; mods += it.modifiers }
        assertEquals(Mode.entries.toSet(), modes)
        assertEquals(Modifier.entries.toSet(), mods)
        for (m in Mode.entries) if (m.intro > 1) assertEquals("intro of $m", m, LevelForge.level(m.intro).phases[0].mode)
    }
}
