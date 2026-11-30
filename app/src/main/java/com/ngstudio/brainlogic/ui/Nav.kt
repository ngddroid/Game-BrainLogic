package com.ngstudio.brainlogic.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ngstudio.brainlogic.game.GameRequest

sealed class Screen {
    data object Intro : Screen()
    data object Onboarding : Screen()
    data object Home : Screen()
    /** [nonce] makes "retry" a fresh screen even for the same request. */
    data class Game(val request: GameRequest, val nonce: Long = System.nanoTime()) : Screen()
    data object Settings : Screen()
    data class Legal(val page: String) : Screen()
}

/** A tiny back stack. The Home screen keeps its tab here so it survives a trip into a vault. */
object Nav {
    val stack = mutableStateListOf<Screen>(Screen.Intro)
    val top: Screen get() = stack.last()
    var tab by mutableIntStateOf(0)
    /** Level card to show on the map (level number), or 0. */
    var levelCard by mutableIntStateOf(0)
    var lockedCard by mutableIntStateOf(0)
    /** Incremented to ask the map to scroll to the current level. */
    var mapFocus by mutableIntStateOf(0)
    var toast by mutableStateOf<String?>(null)

    fun push(s: Screen) { stack.add(s) }
    fun pop(): Boolean { if (stack.size <= 1) return false; stack.removeAt(stack.size - 1); return true }
    fun replace(s: Screen) { stack[stack.size - 1] = s }
    fun reset(s: Screen) { stack.clear(); stack.add(s) }
}
