package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.LocalRow
import de.felixlf.gradingscale2.entities.sync.store.NewNotice
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet

/**
 * Tells which levels a pull takes from a rubric, or grades would lose their level without a word, and which rubrics lose their
 * whole scale. Call it in the savepoint of the row. Whether any grade or evaluation is concerned is asked when the notice is
 * read, because later pages may still bring it or change it.
 */
internal class LostLevels(private val transaction: SyncTransaction) {
    /** Read it before the rubric is written. Null if the rubric is not stored or is damaged. */
    suspend fun keysOf(rubricKey: RowKey): ImmutableSet<String>? = stored(rubricKey)?.let { keysOf(it) }

    /** Call it after [written] is stored, with the keys from before. [deviceId] wrote the server's version. */
    suspend fun tellRemoved(before: ImmutableSet<String>?, written: SyncItem.Rubric, deviceId: String) {
        if (before == null) return
        val removed = (before - keysOf(written.rubric)).toImmutableSet()
        if (removed.isNotEmpty()) tell(written.key, written.rubric.name, removed, deviceId)
    }

    /**
     * A grade that another device deleted takes its level from every "one per grade" rubric on its scale, also from one that
     * holds a copy of the levels: the stored scale counts while it is there.
     */
    suspend fun tellDeleted(grade: SyncItem.Grade, deviceId: String) {
        transaction.relations.onePerGradeRubricsOf(grade.scaleId).forEach { rubricKey ->
            val rubric = stored(rubricKey) ?: return@forEach
            tell(rubricKey, rubric.name, persistentSetOf(grade.id), deviceId)
        }
    }

    /**
     * Another device deleted the scale, which was stored here. Also a rubric without evaluations is told, because one may
     * come with the same pages.
     */
    suspend fun tellScaleDeleted(scaleId: String, deviceId: String) {
        transaction.relations.rubricsOf(scaleId).forEach { rubricKey ->
            val rubric = stored(rubricKey) ?: return@forEach
            transaction.notices.put(NewNotice.ScaleGone(rubricKey, rubric.name, scaleId), deviceId)
        }
    }

    private suspend fun tell(rubricKey: RowKey, rubricName: String, levelKeys: ImmutableSet<String>, deviceId: String) {
        transaction.notices.put(NewNotice.LevelsGone(rubricKey, rubricName, levelKeys), deviceId)
    }

    private suspend fun keysOf(rubric: Rubric): ImmutableSet<String> =
        RubricLevelKeys.of(rubric, transaction.localRows.gradeScale(rubric.gradeScaleId).getOrNull())

    private suspend fun stored(rubricKey: RowKey): Rubric? =
        ((transaction.localRows.read(rubricKey) as? LocalRow.Present)?.item as? SyncItem.Rubric)?.rubric
}
