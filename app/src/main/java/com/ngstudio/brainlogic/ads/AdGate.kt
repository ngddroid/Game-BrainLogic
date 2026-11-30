package com.ngstudio.brainlogic.ads

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ngstudio.brainlogic.BuildConfig

/**
 * Rewarded-ad gate. Ads are always started by the player and always clearly labelled.
 * Debug and QA builds show a simulated ad (no network, no SDK). Release builds have no ads until a real
 * provider is wired in here; every "watch ad" button checks [enabled] and is hidden when it is false.
 */
object AdGate {
    enum class Placement(val label: String) {
        UNLOCK_LEVEL("Unlock this level"), DOUBLE_COINS("Double your coins"), CONTINUE("Keep playing"), EXTRA_SPIN("Extra spin"),
    }

    val enabled: Boolean get() = BuildConfig.ADS_UNLOCK_ENABLED

    /** The simulated ad currently on screen (drawn by AdSimOverlay), or null. */
    var showing by mutableStateOf<Request?>(null); private set

    class Request(val placement: Placement, val onDone: (rewarded: Boolean) -> Unit)

    fun request(placement: Placement, onDone: (rewarded: Boolean) -> Unit) {
        if (!enabled) { onDone(false); return }
        showing = Request(placement, onDone)
    }

    fun finish(rewarded: Boolean) {
        val r = showing ?: return
        showing = null
        r.onDone(rewarded)
    }
}
