package com.ngstudio.brainlogic.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** The in-app QA autopilot answers after a short human-like pause at 60 fps. It must still get 3 stars. */
class BotTimingTest {
    @Test
    fun autopilotTimingGetsThreeStars() {
        for (n in listOf(1001, 1301, 2001, 501, 301)) {
            val run = VaultRun(LevelForge.level(n))
            run.start()
            var wait = 0.0
            var t = 0.0
            val events = ArrayList<String>()
            while (!run.finished && t < 400_000) {
                run.step(16.6); t += 16.6
                events += run.drain()
                if (run.state != VaultRun.State.CUE && run.state != VaultRun.State.INPUT && run.state != VaultRun.State.MEMORIZE && run.state != VaultRun.State.PREVIEW) { wait = 0.0; continue }
                wait += 16.6
                if (run.state == VaultRun.State.MEMORIZE && wait > 700) { run.goEarly(); wait = 0.0; continue }
                if (wait < 380 + (n % 7) * 25) continue
                run.botAnswer()?.let { run.tap(it); wait = 0.0; events += run.drain() }
            }
            val misses = events.filter { it.startsWith("{\"e\":\"miss\"") }
            assertEquals("L$n misses: ${misses.take(3)}", 3, run.stars)
        }
    }
}
