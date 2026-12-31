package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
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
     * needs the class is about to bring it back with them. A row whose missing parent can still come back here is left too.
     */
    suspend fun markDeleted(deletedInPull: Set<RowKey>) {
        val heldKeys = transaction.parkedRows.heldKeys()
        if (transaction.relations.rootsOnlyOnServer().any { !heldKeys.holds(it) }) {
            // Nothing deletes these rows without an entry: the tables were emptied, and what is missing proves no deletion.
            Napier.e { "Rows and sync tables do not fit together: no children are deleted" }
            return
        }
        val returning = transaction.wantedParents() + livingParkedKeys()
        val orphans = transaction.relations.childrenOnlyOnServer()
            .filterNot { heldKeys.holds(it) || isMemberOfOneOf(deletedInPull, it) }
            .filterNot { hasReturningParent(it, returning) }
        if (orphans.isNotEmpty()) transaction.savepoint { recorded { orphans.forEach { changes.mark(it) } } }
    }

    private suspend fun livingParkedKeys(): Set<RowKey> =
        transaction.parkedRows.all().map { RemoteRow.of(it) }.filter { it.isAlive }.mapNotNull { it.key }.toSet()

    private suspend fun hasReturningParent(key: RowKey, returning: Set<RowKey>): Boolean =
        parentsNamedIn(key).any { it in returning && transaction.localRows.read(it) == LocalRow.Gone }

    /** The other rows do not name them, and are marked in the pull that deletes the parent. */
    private fun parentsNamedIn(key: RowKey): List<RowKey> = key.components.let { ids ->
        when (key.collection) {
            SyncCollectionType.ClassMembers -> SyncItem.ClassMember(ids[0], ids[1], position = 0).parents
            SyncCollectionType.RosterRows -> SyncItem.RosterRow(ids[0], ids[1], position = 0, leftClass = false).parents
            SyncCollectionType.CriterionGrades -> SyncItem.CriterionGrade(ids[0], ids[1], ids[2], levelKey = "").parents
            else -> emptyList()
        }
    }

    private fun isMemberOfOneOf(deletedInPull: Set<RowKey>, key: RowKey): Boolean =
        key.collection == SyncCollectionType.ClassMembers &&
            deletedInPull.any { it.collection == SyncCollectionType.Classes && it.components.first() == key.components.first() }
}
