package de.felixlf.gradingscale2.navigation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/**
 * Before all data is removed: closes every screen above the lists, and the Undo that would write a part of the data back.
 * Returns when their ViewModels are gone and the last save, which a closing screen still finishes (`RubricAutoSaver`),
 * had time to end. Needs a frame clock, so call it from a composition's scope.
 */
internal suspend fun AppNavController.leaveScreens(snackbarHostState: SnackbarHostState) {
    startOver()
    // The first frame closes the screens, a message that waited behind the current one comes up in the next.
    repeat(CLOSING_FRAMES) {
        snackbarHostState.currentSnackbarData?.dismiss()
        withFrameNanos {}
    }
    delay(LAST_SAVE)
}

private const val CLOSING_FRAMES = 5
private val LAST_SAVE = 500.milliseconds
