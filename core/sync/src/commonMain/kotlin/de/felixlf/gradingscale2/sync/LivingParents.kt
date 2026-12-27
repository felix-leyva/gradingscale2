package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncRowEncoder
import de.felixlf.gradingscale2.entities.sync.store.KnownRows

/**
 * Whether the server will take a child: each parent has to be alive there or come in the same batch. Remembers the
 * answers, because the rows of one evaluation share their parents. For one transaction only.
 */
internal class LivingParents(
    private val knownRows: KnownRows,
    private val heldTombstoneKeys: Set<String>,
) {
    private val aliveOnServer = mutableMapOf<RowKey, Boolean>()

    suspend fun areAlive(parents: List<RowKey>, inBatch: Set<RowKey>): Boolean =
        parents.all { parent -> parent in inBatch || aliveOnServer.getOrPut(parent) { isAliveOnServer(parent) } }

    private suspend fun isAliveOnServer(parent: RowKey): Boolean =
        knownRows.find(parent)?.isDeleted == false && !isHeldTombstone(parent)

    private fun isHeldTombstone(parent: RowKey): Boolean =
        SyncRowEncoder.encodeKey(parent).fold(ifLeft = { false }, ifRight = { it in heldTombstoneKeys })
}
