package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * Whether other devices will have the criterion of a grade. The server does not check that: a grade that arrives before its
 * criterion would be taken there for one that lost it, and be deleted for everyone. For one transaction only.
 */
internal class GradePlaces(private val transaction: SyncTransaction) {
    /**
     * The leaves of the server's version, for each rubric with an unsent change, also one of an old copy. Null for the others:
     * they hold no grade back.
     */
    private val leavesOnServer = mutableMapOf<RowKey, Set<String>?>()

    suspend fun hasPlace(grade: SyncItem.CriterionGrade, inBatch: Set<RowKey>): Boolean {
        val rubricKey = transaction.localRows.rubricKeyOf(grade)
        if (rubricKey == null || rubricKey in inBatch) return true
        if (rubricKey !in leavesOnServer) leavesOnServer[rubricKey] = readLeaves(rubricKey)
        val leaves = leavesOnServer[rubricKey]
        return leaves == null || grade.criterionId in leaves
    }

    private suspend fun readLeaves(rubricKey: RowKey): Set<String>? {
        val known = transaction.knownRows.find(rubricKey)
        val hasEntry = transaction.changes.unsent(rubricKey) != null || transaction.changes.oldCopy(rubricKey) != null
        val isChanged = hasEntry && RowChange.between(transaction.localRows.read(rubricKey), known) != RowChange.Nothing
        return if (isChanged) leavesOf(known) else null
    }

    /** None if nobody can tell, so that the grade waits. */
    private fun leavesOf(known: KnownRow?): Set<String> {
        val rubric = known?.base?.let { SyncBase.read(known.key, it).getOrNull() } as? SyncItem.Rubric
        return rubric?.rubric?.leafCriterionIds.orEmpty()
    }
}
