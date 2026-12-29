package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.rubric.DeletedScaleLevels
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction

/**
 * A scale that was deleted elsewhere leaves its levels in the rubrics that use it here, as when the teacher deletes it. A
 * rubric that has a copy keeps it: it comes from the device that deleted the scale, and is newer than the scale here.
 */
internal class ScaleLevelsKeeper(
    private val transaction: SyncTransaction,
    private val arrivals: RubricArrivalWatch,
) {
    /**
     * Call it before the scale is deleted, in the same savepoint: if one rubric cannot be written, the scale stays too. A
     * damaged scale or rubric does not stop the deletion, as in the app. [deviceId] deleted the scale.
     */
    suspend fun keepLevelsOf(scaleId: String, deviceId: String) {
        val scale = transaction.localRows.gradeScale(scaleId).getOrNull() ?: return
        val written = transaction.relations.rubricsWithoutLevelsOf(scaleId).filter { keepLevelsIn(it, scale, deviceId) }
        transaction.recordChanged(written)
    }

    private suspend fun keepLevelsIn(rubricKey: RowKey, scale: GradeScale, deviceId: String): Boolean {
        val stored = (transaction.localRows.read(rubricKey) as? LocalRow.Present)?.item as? SyncItem.Rubric ?: return false
        val rubric = DeletedScaleLevels.keepIn(stored.rubric, scale) ?: return false
        arrivals.beforeWrite(rubricKey, deviceId)
        return transaction.rowWriter.write(stored.copy(rubric = rubric))
    }
}
