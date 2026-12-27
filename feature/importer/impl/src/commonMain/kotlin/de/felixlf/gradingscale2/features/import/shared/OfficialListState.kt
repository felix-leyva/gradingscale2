package de.felixlf.gradingscale2.features.import.shared

import de.felixlf.gradingscale2.entities.features.shared.OfficialScale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.StringResource

/** The "Official" section of the grade scales: today's public catalogue, filtered. */
internal data class OfficialListState(
    val scales: ImmutableList<OfficialScale> = persistentListOf(),
    val isLoading: Boolean = false,
    val error: StringResource? = null,
)
