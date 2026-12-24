package de.felixlf.gradingscale2.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * How many dark titles lie behind the system's status bar. A count and not a flag: when one editor replaces another
 * (Duplicate), the new title comes before the old one goes.
 */
@Stable
internal class DarkTitles {
    private var count by mutableIntStateOf(0)

    val isAnyShown: Boolean get() = count > 0

    fun enter() {
        count++
    }

    fun leave() {
        count--
    }
}

internal val LocalDarkTitles = staticCompositionLocalOf { DarkTitles() }

/**
 * True while an editing title fills the status bar, so the system's icons are light. What else lies under the status bar,
 * as a navigation rail beside the title, must then be as dark as the title.
 */
@Composable
fun isDarkTitleShown(): Boolean = LocalDarkTitles.current.isAnyShown

/** Keeps the clock and battery icons light while the caller is on screen. For titles whose colour fills the status bar. */
@Composable
internal fun DarkTitleBehindStatusBar() {
    val darkTitles = LocalDarkTitles.current
    DisposableEffect(darkTitles) {
        darkTitles.enter()
        onDispose { darkTitles.leave() }
    }
}
