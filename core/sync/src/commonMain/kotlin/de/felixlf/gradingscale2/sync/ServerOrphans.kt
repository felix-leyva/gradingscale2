package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import io.github.aakira.napier.Napier

/**
 * Deletes on the server what went here with a deleted parent: the device that deleted the parent did not know these children,
 * so nobody else does it. A `DISCARDED` entry stays beside the new one, because the notice is still needed.
 */
internal class ServerOrphans(private val transaction: SyncTransaction) {
    /**
     * Call it after all other repairs, or it takes a row for an orphan that one of them is about to write. [deletedInPull]: the
     * rows with a tombstone in this pull. The members of a class among them are left for the next pull: another device that
     * needs the class is about to bring it back with them.
     */
    suspend fun markDeleted(deletedInPull: Set<RowKey>) {
        val heldKeys = transaction.parkedRows.heldKeys()
        if (transaction.relations.rootsOnlyOnServer().any { !heldKeys.holds(it) }) {
            // Nothing deletes these rows without an entry: the tables were emptied, and what is missing proves no deletion.
            Napier.e { "Rows and sync tables do not fit together: no children are deleted" }
            return
        }
        val orphans = transaction.relations.childrenOnlyOnServer()
            .filterNot { heldKeys.holds(it) || isMemberOfOneOf(deletedInPull, it) }
        if (orphans.isNotEmpty()) transaction.savepoint { recorded { orphans.forEach { changes.mark(it) } } }
    }

    private fun isMemberOfOneOf(deletedInPull: Set<RowKey>, key: RowKey): Boolean =
        key.collection == SyncCollectionType.ClassMembers &&
            deletedInPull.any { it.collection == SyncCollectionType.Classes && it.components.first() == key.components.first() }
}
