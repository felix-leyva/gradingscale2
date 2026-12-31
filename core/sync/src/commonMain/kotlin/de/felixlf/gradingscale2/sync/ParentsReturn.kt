package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere
import de.felixlf.gradingscale2.entities.sync.store.KnownRow
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf

/**
 * Brings back the deleted class and rubric that a waiting evaluation needs, from the content that `sync_row` keeps. Whether the
 * deletion was made here and is still unsent, or the server has it, makes no difference.
 */
internal class ParentsReturn(
    private val transaction: SyncTransaction,
    private val reader: WaitingRowReader,
) {
    private val classReturn = ClassReturn(transaction)

    /** Also those whose return was refused: [tellRubrics] sees that they have no evaluation. */
    private var returnedRubrics: PersistentMap<RowKey, DeletedWhere> = persistentMapOf()

    /** Those that miss no class are left out. */
    suspend fun byMissingClass(evaluations: List<WaitingRow>): Map<RowKey, List<WaitingRow>> =
        byParent(evaluations, SyncCollectionType.Classes).filterKeys { isMissing(it) }

    /** Those that miss a class are left out: they come back with it, or it was refused and they wait with it. */
    suspend fun byOnlyMissingRubric(evaluations: List<WaitingRow>): Map<RowKey, List<WaitingRow>> =
        byParent(evaluations.filter { missingParentsOf(it).size == 1 }, SyncCollectionType.Rubrics).filterKeys { isMissing(it) }

    /** Every parent that [evaluations] miss, each once. The content of all of them has to be known. */
    suspend fun bringBack(evaluations: List<WaitingRow>) =
        evaluations.flatMap { missingParentsOf(it) }.distinct().forEach { bringBack(it) }

    private fun byParent(evaluations: List<WaitingRow>, collection: SyncCollectionType): Map<RowKey, List<WaitingRow>> =
        evaluations.groupBy { row -> row.item.parents.first { it.collection == collection } }

    private suspend fun missingParentsOf(evaluation: WaitingRow): List<RowKey> = evaluation.item.parents.filter { isMissing(it) }

    private suspend fun isMissing(key: RowKey): Boolean = transaction.localRows.read(key) == LocalRow.Gone

    /**
     * What the server has as deleted, or in another version, is sent. If it still has exactly this, the deletion was never sent
     * and ends here; one that was refused would else stay listed as a change that could not be sent.
     */
    private suspend fun bringBack(key: RowKey) {
        val known = transaction.knownRows.find(key)
        transaction.rowWriter.write(checkNotNull(reader.contentOf(key)))
        val change = RowChange.between(transaction.localRows.read(key), known)
        if (change == RowChange.Nothing) transaction.changes.drop(key) else transaction.recordChanged(listOf(key))
        if (key.collection != SyncCollectionType.Rubrics) return
        deletedWhere(known)?.let { returnedRubrics = returnedRubrics.putting(key, it) }
    }

    /** Null: it was deleted before the account was restored, so nobody uses it again. */
    private fun deletedWhere(known: KnownRow?): DeletedWhere? = when {
        known?.isDeleted != true -> DeletedWhere.HERE
        known.isFromBefore -> null
        else -> DeletedWhere.UNKNOWN
    }

    /**
     * Call it when all [evaluations] that waited have had their chance: they come in several groups, and the notice names the first
     * one that is stored. No other one can have a rubric that was gone.
     */
    suspend fun tellRubrics(evaluations: List<WaitingRow>) {
        val devices = evaluations.associate { it.key to it.upsert.by }
        returnedRubrics.forEach { (rubricKey, deleted) ->
            val evaluationKey = transaction.relations.firstEvaluationWith(rubricKey.components.first())
            if (evaluationKey != null) transaction.tellRubricIsBack(rubricKey, deleted, devices[evaluationKey])
        }
    }

    /** Call it when [evaluations] and their rosters are stored again: they name the members. */
    suspend fun completeClass(classKey: RowKey, evaluations: List<WaitingRow>) {
        classReturn.completeMembers(classKey)
        val devices = evaluations.associate { it.key to it.upsert.by }
        classReturn.tell(classKey, wasDeletedHere = true) { evaluationKey -> devices[evaluationKey] }
    }
}
