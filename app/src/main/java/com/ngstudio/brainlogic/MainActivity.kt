package com.ngstudio.brainlogic

import android.app.Activity
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import com.ngstudio.brainlogic.audio.Sound
import com.ngstudio.brainlogic.data.Save
import com.ngstudio.brainlogic.game.GameRequest
import com.ngstudio.brainlogic.godot.Playfield
import com.ngstudio.brainlogic.ui.AppRoot
import com.ngstudio.brainlogic.ui.Nav
import com.ngstudio.brainlogic.ui.Screen
import org.godotengine.godot.Godot
import org.godotengine.godot.GodotFragment
import org.godotengine.godot.GodotHost
import org.godotengine.godot.plugin.GodotPlugin

/**
 * One activity. The Godot playfield (a GodotFragment created once per process) sits under the Compose UI.
 * Menus are drawn over Godot's animated realm backdrop; in a vault the Compose layer is a transparent HUD.
 */
class MainActivity : FragmentActivity(), GodotHost {
    private var godotFragment: GodotFragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        immersive()
        if (BuildConfig.DEBUG_TOOLS) debugExtras()
        val root = FrameLayout(this)
        // Godot only draws and gets touches; blocking focus keeps the back key flowing to Compose's BackHandlers
        // (Godot's render view would otherwise take focus and swallow it).
        val godotBox = FrameLayout(this).apply { id = R.id.godot_container; isFocusable = false; descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS }
        root.addView(godotBox, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(ComposeView(this).apply { setContent { AppRoot() } }, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)
        window.setBackgroundDrawable(null)
        if (supportFragmentManager.findFragmentById(R.id.godot_container) != null) startGodot()
        else root.post { if (!isFinishing) startGodot() }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (BuildConfig.DEBUG_TOOLS) debugExtras()
    }

    private fun debugExtras() {
        Save.debugAutopilot = intent.getBooleanExtra("autopilot", Save.debugAutopilot)
        Save.debugBadPilot = intent.getBooleanExtra("badpilot", false)
        intent.getIntExtra("clearTo", 0).takeIf { it > 0 }?.let { Save.debugClearTo(it) }
        intent.getIntExtra("addCoins", 0).takeIf { it > 0 }?.let { Save.debugAddCoins(it) }
        if (intent.getBooleanExtra("resetSave", false)) Save.resetProgress()
        if (intent.getBooleanExtra("skipIntro", false)) { if (!Save.onboarded) Save.completeOnboarding(); Nav.reset(Screen.Home) }
        intent.getStringExtra("tab")?.let { t -> Nav.tab = listOf("map", "arcade", "store", "profile").indexOf(t).coerceAtLeast(0) }
        intent.getStringExtra("screen")?.let { s ->
            when (s) {
                "settings" -> { Nav.reset(Screen.Home); Nav.push(Screen.Settings) }
                "terms", "privacy" -> { Nav.reset(Screen.Home); Nav.push(Screen.Legal(s)) }
                "onboarding" -> Nav.reset(Screen.Onboarding)
            }
        }
        intent.getIntExtra("playLevel", 0).takeIf { it > 0 }?.let { n ->
            if (!Save.onboarded) Save.completeOnboarding()
            Nav.reset(Screen.Home)
            Nav.push(Screen.Game(GameRequest.Level(n)))
        }
        intent.getStringExtra("play")?.let { p ->
            if (!Save.onboarded) Save.completeOnboarding()
            Nav.reset(Screen.Home)
            when (p) {
                "daily" -> Nav.push(Screen.Game(GameRequest.Daily))
                "blitz" -> Nav.push(Screen.Game(GameRequest.Blitz))
            }
        }
    }

    private fun startGodot() {
        if (Playfield.failed) return
        val existing = supportFragmentManager.findFragmentById(R.id.godot_container) as? GodotFragment
        if (existing != null) { godotFragment = existing; return }
        try {
            val f = GodotFragment()
            godotFragment = f
            supportFragmentManager.beginTransaction().replace(R.id.godot_container, f).commitNowAllowingStateLoss()
        } catch (e: Throwable) { Playfield.onFailed("fragment: $e") }
    }

    override fun getActivity(): Activity = this
    override fun getGodot(): Godot? = godotFragment?.godot
    override fun getCommandLine(): MutableList<String> = Playfield.commandLine().toMutableList()
    override fun getHostPlugins(engine: Godot): Set<GodotPlugin> = setOf(Playfield.createBridge(engine))
    override fun onGodotForceQuit(instance: Godot) { Playfield.onFailed("force quit") }
    override fun onGodotRestartRequested(instance: Godot) { Playfield.onFailed("restart requested") }

    private fun immersive() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private var focusReq: AudioFocusRequest? = null
    private fun requestAudioFocus() {
        val am = getSystemService(AudioManager::class.java) ?: return
        val req = focusReq ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setOnAudioFocusChangeListener { change ->
                when (change) {
                    AudioManager.AUDIOFOCUS_GAIN -> Sound.onResume()
                    AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> Sound.onPause()
                }
            }.build().also { focusReq = it }
        try { am.requestAudioFocus(req) } catch (_: Exception) {}
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }

    override fun onPause() {
        super.onPause()
        Sound.onPause()
        Playfield.session?.let { if (it.outcome == null) it.pauseGame(true) }
        focusReq?.let { r -> try { getSystemService(AudioManager::class.java)?.abandonAudioFocusRequest(r) } catch (_: Exception) {} }
        Save.persist()
    }

    override fun onResume() {
        super.onResume()
        requestAudioFocus()
        Sound.onResume()
        immersive()
    }
}
