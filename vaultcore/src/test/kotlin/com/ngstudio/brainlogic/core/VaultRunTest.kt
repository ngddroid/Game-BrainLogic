package com.ngstudio.brainlogic.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plays vaults with bots: a perfect player must always win with 3 stars, a clumsy one must lose real levels. */
class VaultRunTest {

    /** Runs [run] to the end. [answer] picks a slot or null to wait. Returns all events. */
    private fun play(run: VaultRun, maxMs: Int = 600_000, answer: (VaultRun) -> Int?): List<String> {
        val ev = ArrayList<String>()
        run.start()
        var t = 0
        var wait = 0
        while (!run.finished && t < maxMs) {
            run.step(16.0); t += 16
            ev += run.drain()
            if (run.state == VaultRun.State.MEMORIZE && t % 800 == 0) run.goEarly()
            wait += 16
            if (wait >= 160) {
                val s = answer(run)
                if (s != null) { run.tap(s); ev += run.drain(); wait = 0 }
            }
        }
        ev += run.drain()
        return ev
    }

    private val sample: List<Int> = (1..10) + Mode.entries.map { it.intro }.filter { it > 10 } +
        Modifier.entries.map { it.intro } + listOf(11, 20, 50, 99, 100, 500, 999, 1000, 2500, 5000, 7777, 9990, 10000)

    @Test
    fun perfectPlayerWinsEverything() {
        for (n in sample.distinct().sorted()) {
            val run = VaultRun(LevelForge.level(n))
            val ev = play(run) { it.botAnswer() }
            assertTrue("L$n should be won (state ${run.state})", run.won)
            assertEquals("L$n stars", 3, run.stars)
            assertEquals("L$n trials", run.level.trials, run.trialsDone)
            assertTrue("L$n has a won event", ev.any { it.startsWith("{\"e\":\"won\"") })
        }
    }

    @Test
    fun guidedLevelsCannotBeLost() {
        for (n in 1..10) {
            val run = VaultRun(LevelForge.level(n))
            var k = 0
            play(run) { r -> k++; if (k % 3 == 0) r.botAnswer() else r.botWrong() }
            assertTrue("L$n must still be won", run.won)
            assertTrue("L$n lost stars for mistakes", run.stars < 3)
        }
    }

    @Test
    fun clumsyPlayerLosesRealLevels() {
        for (n in listOf(11, 61, 150, 1000)) {
            val run = VaultRun(LevelForge.level(n))
            play(run) { it.botWrong() }
            assertTrue("L$n should be lost", run.state == VaultRun.State.LOST)
            assertTrue("revive works once", run.revive(2))
            assertFalse("only once", run.revive(2))
        }
    }

    @Test
    fun idlePlayerTimesOut() {
        val run = VaultRun(LevelForge.level(25))
        play(run) { null }
        assertEquals(VaultRun.State.LOST, run.state)
        assertTrue(run.stats.timeouts >= 3)
    }

    @Test
    fun shieldAbsorbsAMiss() {
        val run = VaultRun(LevelForge.level(30))
        run.start()
        assertTrue(run.armShield())
        var guard = 0
        while (run.state != VaultRun.State.CUE && guard++ < 2000) run.step(16.0)
        run.tap(run.botWrong()!!)
        assertEquals(3, run.lives)
        assertFalse(run.shieldArmed)
    }

    @Test
    fun dailyBlitzPracticeArePlayable() {
        val daily = VaultRun(LevelForge.daily(20_000, 120))
        play(daily) { it.botAnswer() }
        assertTrue(daily.won)
        val blitz = VaultRun(LevelForge.blitz(7))
        play(blitz, maxMs = 2_000_000) { it.botAnswer() }
        assertTrue(blitz.won)
        for (m in Mode.entries) {
            val p = VaultRun(LevelForge.practice(m, 9, 3))
            play(p) { it.botAnswer() }
            assertTrue("practice $m", p.won)
        }
    }
}
