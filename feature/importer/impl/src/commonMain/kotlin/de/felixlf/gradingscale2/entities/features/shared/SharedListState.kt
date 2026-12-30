package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.SharedEntry
import de.felixlf.gradingscale2.entities.sharing.SharingError
import kotlinx.collections.immutable.ImmutableList

internal sealed interface SharedListState {
    data object NoCountry : SharedListState

    data object Loading : SharedListState

    /** Already filtered by the query. [hiddenCount] more would be [entries], had the teacher not hidden or blocked them. */
    data class Results(val entries: ImmutableList<SharedEntry>, val hiddenCount: Int = 0) : SharedListState

    data class Failed(val error: SharingError) : SharedListState
}
