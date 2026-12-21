package de.felixlf.gradingscale2.entities.features.classes.common

import de.felixlf.gradingscale2.entities.uimodel.UiText
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase

/** One ShowTextSnackbarUseCase call; [onUndo] is invoked by the test to play the Undo tap. */
internal data class RecordedSnackbar(val message: UiText, val onUndo: (suspend () -> Unit)?) {
    val text: String get() = (message as UiText.Dynamic).value
}

internal fun MutableList<RecordedSnackbar>.recorder(): ShowTextSnackbarUseCase =
    ShowTextSnackbarUseCase { message, onUndo -> add(RecordedSnackbar(message, onUndo)) }

internal val List<RecordedSnackbar>.texts: List<String> get() = map { it.text }
