package de.felixlf.gradingscale2.navigation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/** Before all data of the device is removed: [leave], back to the start of the app. */
internal suspend fun AppNavController.leaveScreens(snackbarHostState: SnackbarHostState) = leave(snackbarHostState) { startOver() }

/** Before the first sync changes the data: [leave], but the teacher ends on the tab where they were (#363). */
internal suspend fun AppNavController.closeScreensAboveLists(snackbarHostState: SnackbarHostState) {
    val tab = state.tab
    leave(snackbarHostState) {
        closeScreens()
        // Only leaving Import cancels a running download, which would write after the first sync.
        if (tab == Destinations.GradeImporter) selectTab(Destinations.GradeScaleList)
    }
    selectTab(tab)
}

/**
 * Closes every screen above the lists with [close], and the Undo that would write a part of the old data back. Returns
 * when their ViewModels are gone and the last save, which a closing screen still finishes (`RubricAutoSaver`), had time
 * to end. Needs a frame clock, so call it from a composition's scope.
 */
private suspend fun AppNavController.leave(snackbarHostState: SnackbarHostState, close: AppNavController.() -> Unit) {
    close()
    // The first frame closes the screens, a message that waited behind the current one comes up in the next.
    repeat(CLOSING_FRAMES) {
        snackbarHostState.currentSnackbarData?.dismiss()
        withFrameNanos {}
    }
    delay(LAST_SAVE)
}

private const val CLOSING_FRAMES = 5
private val LAST_SAVE = 500.milliseconds
