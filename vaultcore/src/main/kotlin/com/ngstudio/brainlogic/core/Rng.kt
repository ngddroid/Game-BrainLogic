package com.ngstudio.brainlogic.core

/**
 * Small deterministic random generator (SplitMix64). Every level, daily vault and cue stream is built from one,
 * so the same level number always gives the same vault on every device.
 */
class Rng(seed: Long) {
    private var state = seed

    fun nextLong(): Long {
        state += -0x61c8864680b583ebL
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    /** Uniform in [0, 1). */
    fun nextDouble(): Double = (nextLong() ushr 11).toDouble() / (1L shl 53).toDouble()

    /** Uniform in [0, n). */
    fun nextInt(n: Int): Int {
        require(n > 0) { "n must be positive" }
        return ((nextLong() ushr 1) % n).toInt()
    }

    fun range(lo: Int, hiInclusive: Int): Int = lo + nextInt(hiInclusive - lo + 1)

    fun chance(p: Double): Boolean = nextDouble() < p

    fun <T> pick(list: List<T>): T = list[nextInt(list.size)]

    fun <T> shuffled(list: List<T>): MutableList<T> {
        val out = list.toMutableList()
        for (i in out.size - 1 downTo 1) {
            val j = nextInt(i + 1)
            val t = out[i]; out[i] = out[j]; out[j] = t
        }
        return out
    }

    /** Standard normal sample (Box–Muller). */
    fun gaussian(): Double {
        val u1 = nextDouble().coerceAtLeast(1e-12)
        val u2 = nextDouble()
        return kotlin.math.sqrt(-2.0 * kotlin.math.ln(u1)) * kotlin.math.cos(2.0 * Math.PI * u2)
    }

    companion object {
        /** Mixes two values into a well-spread seed. */
        fun mix(a: Long, b: Long): Long {
            var z = a * -0x61c8864680b583ebL + b
            z = (z xor (z ushr 33)) * -0xae502812aa7333L
            z = (z xor (z ushr 33)) * -0x3b314601e57a13adL
            return z xor (z ushr 33)
        }
    }
}
