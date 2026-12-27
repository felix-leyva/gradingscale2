package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.store.FrozenRow
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.ServerMeta
import kotlinx.collections.immutable.ImmutableList

/** A frozen batch with its [rows] in the order they are sent, and the answer of the server that it was numbered after. */
internal class NextBatch(
    val batch: FrozenBatch,
    val rows: ImmutableList<FrozenRow>,
    val meta: ServerMeta,
)
