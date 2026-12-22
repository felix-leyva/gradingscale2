package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.lifecycle.SavedStateHandle
import androidx.savedstate.SavedState
import androidx.savedstate.read
import androidx.savedstate.savedState
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardSnapshot
import de.felixlf.gradingscale2.entities.features.rubric.wizard.WizardSnapshotCodec

/** Keeps the wizard in the saved state of its navigation entry, which Android restores after it ended the app. */
internal object WizardSavedState {
    private const val HANDLE_KEY = "createRubricWizard"
    private const val SNAPSHOT_KEY = "snapshot"

    fun restore(savedStateHandle: SavedStateHandle): WizardSnapshot? = savedStateHandle
        .get<SavedState>(HANDLE_KEY)
        ?.read { getStringOrNull(SNAPSHOT_KEY) }
        ?.let(WizardSnapshotCodec::decode)

    /** [snapshot] is read and turned into text only when Android asks for it, not on every edit. */
    fun register(savedStateHandle: SavedStateHandle, snapshot: () -> WizardSnapshot?) =
        savedStateHandle.setSavedStateProvider(HANDLE_KEY) {
            savedState { snapshot()?.let(WizardSnapshotCodec::encode)?.let { putString(SNAPSHOT_KEY, it) } }
        }
}
