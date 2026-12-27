package de.felixlf.gradingscale2.entities.sync.transport

import de.felixlf.gradingscale2.entities.sync.ServerRow
import kotlinx.collections.immutable.ImmutableList

/**
 * One page of a pull. [nextSince] is null on the last page; the next page starts there and repeats the rows at that
 * edge. Not a data class: the rows hold pupil names.
 */
class PullPage(
    val rows: ImmutableList<ServerRow>,
    val unreadable: ImmutableList<UnreadableRow>,
    val nextSince: Long?,
)
