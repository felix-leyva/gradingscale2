package de.felixlf.gradingscale2.entities.usecases

import de.felixlf.gradingscale2.entities.uimodel.UiText

/**
 * Snackbars whose text is a [UiText]. Fire-and-forget on an app-lived scope because the action often ends the screen
 * that started it (phone Archive pops the route) and Undo must still work; [ShowSnackbarUseCase] only lets the
 * caller await, so its Undo would die with a popped ViewModel. A new message replaces the visible snackbar (boards
 * never queue). With an Undo: action "Undo", long duration (as the rubric's Undo snackbars). Without: no action, short
 * duration (failure messages), or long with [showLong].
 */
fun interface ShowTextSnackbarUseCase {
    /** [onUndo] runs on the app-lived scope only after the Undo tap; never on dismiss, timeout or replacement. */
    operator fun invoke(message: UiText, onUndo: (suspend () -> Unit)?)

    /** A message without an action which takes longer to read than a short snackbar stays. */
    fun showLong(message: UiText) = invoke(message, onUndo = null)
}
