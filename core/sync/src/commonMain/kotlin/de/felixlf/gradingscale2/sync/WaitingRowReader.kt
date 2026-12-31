package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncBase
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/** Reads the [WaitingRowSituation] of a row. [wantedParents]: see the function of this name. */
internal class WaitingRowReader(
    private val transaction: SyncTransaction,
    private val wantedParents: Set<RowKey>,
) {
    /** [parked]: all server rows that this device holds back. [deletedNow]: rows whose deletion this pass has marked. */
    suspend fun situationOf(row: WaitingRow, parked: Map<RowKey, RemoteRow>, deletedNow: Set<RowKey>): WaitingRowSituation {
        val item = row.item
        val missing = item.parents.filterNot { isStored(it) }
        val canComeBack = missing.all { canComeBack(item, it) }
        val rubricKey = (item as? SyncItem.CriterionGrade)?.let { transaction.localRows.rubricKeyOf(it) }
        val rubric = rubricKey?.let { LocalVersion.read(transaction, it, transaction.knownRows.find(it)) }
        val hasCriterion = item !is SyncItem.CriterionGrade || item.criterionId in rubric?.row?.leafCriterionIds.orEmpty()
        // Until an unsent change of the evaluation is settled, the server can have it on the rubric that has the criterion
        val isPlaceSettled = item is SyncItem.CriterionGrade && rubric?.change == RowChange.Nothing && isUnchanged(item.evaluationKey)
        // A newer version of a stored parent takes no place away, but that of an evaluation can have another rubric
        val doubtfulParents = if (item is SyncItem.CriterionGrade) item.parents else missing
        val isOtherVersionStored = item !is SyncItem.Evaluation && isStored(row.key)
        val isDoubtful = row.remote.isNewerSchema || isOtherVersionStored || rubricKey in parked ||
            doubtfulParents.any { parked[it]?.isAlive == true } || missing.any { !canComeBack(item, it) && it in wantedParents }
        return WaitingRowSituation(
            hasDeadPupil = !row.remote.isNewerSchema && missing.any { isDeadPupil(it) && parked[it]?.isAlive != true },
            isInDoubt = isDoubtful,
            hasDeadParent = missing.any { !canComeBack(item, it) && (it in deletedNow || isDead(it)) },
            canBringParentsBack = item is SyncItem.Evaluation && missing.isNotEmpty() && missing.all { contentOf(it) != null },
            hasLostCriterion = !hasCriterion && canComeBack && isPlaceSettled,
            missesOnlyRosterRow = item is SyncItem.CriterionGrade && hasCriterion && missing.isNotEmpty() && canComeBack,
            hasPlace = hasCriterion && missing.isEmpty(),
        )
    }

    /** Of a deleted rubric or class, from the server's last version: its tombstone carries it too. Null if nobody here knows it. */
    suspend fun contentOf(key: RowKey): SyncItem? =
        transaction.knownRows.find(key)?.base?.let { SyncBase.read(key, it).getOrNull() }

    /** A damaged row is stored: the server's copy may repair it. */
    private suspend fun isStored(key: RowKey): Boolean = transaction.localRows.read(key) != LocalRow.Gone

    private suspend fun isUnchanged(key: RowKey): Boolean =
        RowChange.between(transaction.localRows.read(key), transaction.knownRows.find(key)) == RowChange.Nothing

    private suspend fun isDead(key: RowKey): Boolean = transaction.knownRows.find(key)?.isDeleted == true

    private suspend fun isDeadPupil(key: RowKey): Boolean = key.collection == SyncCollectionType.Students && isDead(key)

    private fun canComeBack(item: SyncItem, parent: RowKey): Boolean = when (item) {
        is SyncItem.Evaluation -> true
        is SyncItem.CriterionGrade -> parent.collection == SyncCollectionType.RosterRows
        else -> false
    }
}
