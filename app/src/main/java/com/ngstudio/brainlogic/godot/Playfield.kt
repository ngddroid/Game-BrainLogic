package com.ngstudio.brainlogic.godot

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ngstudio.brainlogic.data.Save
import com.ngstudio.brainlogic.game.GameSession
import org.godotengine.godot.Godot
import org.godotengine.godot.plugin.GodotPlugin
import org.godotengine.godot.plugin.SignalInfo
import org.godotengine.godot.plugin.UsedByGodot
import org.json.JSONArray
import org.json.JSONObject

/**
 * Owns the embedded Godot playfield (one engine per process; Godot cannot restart in-process).
 * Kotlin runs the game (vaultcore VaultRun via [GameSession]); Godot draws it. docs/MASTER_SCRIPT.md §8.
 */
object Playfield {
    private const val TAG = "Playfield"

    @Volatile var ready = false; private set
    var failed by mutableStateOf(false); private set
    @Volatile var bridge: VaultBridge? = null; private set
    @Volatile var session: GameSession? = null
    var viewW = 0; private set
    var viewH = 0; private set
    /** True when the Godot view should show through Compose (menus with a living backdrop, or a game). */
    var engineUp by mutableStateOf(false); private set

    private val pending = LinkedHashMap<String, String>()

    fun commandLine(): List<String> = listOf("--audio-driver", "Dummy")

    fun createBridge(engine: Godot): VaultBridge = bridge ?: VaultBridge(engine).also { bridge = it }

    internal fun onReady() {
        ready = true
        engineUp = true
        Log.i(TAG, "playfield ready")
        settings()
        val queued = synchronized(pending) { pending.values.toList().also { pending.clear() } }
        queued.forEach { bridge?.command(it) }
    }

    internal fun onViewport(w: Int, h: Int) { viewW = w; viewH = h }

    fun onFailed(why: String) { Log.e(TAG, "Godot unavailable: $why"); failed = true }

    /** Sends a command; before the engine is up, only the latest of each kind is kept. */
    private fun send(o: JSONObject) {
        val json = o.toString()
        val b = bridge
        if (ready && b != null) b.command(json)
        else synchronized(pending) { pending[o.optString("cmd")] = json }
    }

    /** The app theme's accent as "#rrggbb", so Godot's HUD backdrop and Tactical tiles match the menus. */
    private fun accentHex(): String {
        val a = com.ngstudio.brainlogic.ui.theme.Themes.byId(Save.theme).accent
        return "#%02x%02x%02x".format((a.red * 255).toInt(), (a.green * 255).toInt(), (a.blue * 255).toInt())
    }

    fun menu(realm: Int, decor: Boolean = false) = send(JSONObject().put("cmd", "menu").put("realm", realm).put("skin", Save.skin).put("decor", decor).put("accent", accentHex()))
    fun idle() = send(JSONObject().put("cmd", "idle"))
    fun end(token: String? = null) = send(JSONObject().put("cmd", "end").apply { if (token != null) put("token", token) })
    fun pause() = send(JSONObject().put("cmd", "pause"))
    fun resume() = send(JSONObject().put("cmd", "resume"))
    fun scroll(v: Float, realm: Int) = send(JSONObject().put("cmd", "scroll").put("v", v.toDouble()).put("realm", realm))
    fun skin(id: String) = send(JSONObject().put("cmd", "skin").put("id", id))
    fun fx(id: String) = send(JSONObject().put("cmd", "fx").put("id", id))
    fun previewFx(id: String) = send(JSONObject().put("cmd", "preview_fx").put("id", id))
    fun settings() = send(JSONObject().put("cmd", "settings").put("effects", Save.effects).put("quality", Save.quality)
        .put("perf", com.ngstudio.brainlogic.BuildConfig.DEBUG_TOOLS))

    /** Shows the board area between [topPx] and the bottom bar of [bottomPx]. [coinX]/[coinY]: HUD coin icon. */
    fun game(token: String, realm: Int, topPx: Int, bottomPx: Int, coinX: Int, coinY: Int) = send(
        JSONObject().put("cmd", "game").put("token", token).put("realm", realm).put("skin", Save.skin).put("fx", Save.fx).put("accent", accentHex())
            .put("top", topPx).put("bottom", bottomPx).put("coin", JSONArray(listOf(coinX, coinY)))
    )
}

/**
 * Kotlin ↔ GDScript bridge (GDScript: Engine.get_singleton("VaultBridge")).
 * Methods marked @UsedByGodot are called by Godot on its render thread.
 */
class VaultBridge(engine: Godot) : GodotPlugin(engine) {
    override fun getPluginName() = "VaultBridge"
    override fun getPluginSignals(): Set<SignalInfo> = setOf(SignalInfo(SIG_COMMAND, String::class.java))

    @UsedByGodot fun hello(version: Int) {
        Log.i("Playfield", "godot side ready (protocol $version)")
        Playfield.onReady()
    }

    @UsedByGodot fun viewport(width: Int, height: Int) = Playfield.onViewport(width, height)

    /** Advances the current vault by [deltaMs] and returns its events as a JSON array ("" when none). */
    @UsedByGodot fun frame(deltaMs: Double): String = Playfield.session?.frame(deltaMs) ?: ""

    @UsedByGodot fun state(): FloatArray = Playfield.session?.state() ?: EMPTY

    @UsedByGodot fun tap(slot: Int) { Playfield.session?.tap(slot) }

    @UsedByGodot fun event(name: String) { Playfield.session?.onGodotEvent(name) }

    @UsedByGodot fun log(msg: String) { Log.i("Playfield", msg) }

    /** Sends a command JSON to GDScript (any thread; delivered on the render thread). */
    fun command(json: String) { runOnRenderThread { emitSignal(SIG_COMMAND, json) } }

    companion object {
        const val SIG_COMMAND = "command"
        private val EMPTY = FloatArray(2) { if (it == 0) 1f else 0f }
    }
}
