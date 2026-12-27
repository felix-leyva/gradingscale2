package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.sharing.OwnShare
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.collections.immutable.ImmutableList

internal sealed interface MySharedUIState {
    data object Loading : MySharedUIState

    data class Failed(val error: SharingError) : MySharedUIState

    data class Loaded(
        val items: ImmutableList<OwnShare>,
        /** The item "Stop sharing" is asked about. */
        val confirming: OwnShare? = null,
        val isStopping: Boolean = false,
        val stopError: SharingError? = null,
        /** The name of the item which was just stopped, to be said once. */
        val stoppedName: String? = null,
    ) : MySharedUIState
}
