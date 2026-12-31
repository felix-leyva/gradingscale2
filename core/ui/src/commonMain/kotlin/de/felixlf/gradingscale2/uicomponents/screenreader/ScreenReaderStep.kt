package de.felixlf.gradingscale2.uicomponents.screenreader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier

/**
 * Gives [screenReaderTitle] its turn where new content covers the screen without being a modal; else TalkBack stays on the
 * first thing it finds there. Put `watched` on the outermost layout, so that a field focused first keeps the focus.
 */
@Composable
fun ScreenReaderStep(content: @Composable (watched: Modifier) -> Unit) {
    val turn = rememberScreenReaderTurn()
    CompositionLocalProvider(LocalScreenReaderTurn provides turn) {
        content(turn?.run { Modifier.watchFocus() } ?: Modifier)
    }
}
