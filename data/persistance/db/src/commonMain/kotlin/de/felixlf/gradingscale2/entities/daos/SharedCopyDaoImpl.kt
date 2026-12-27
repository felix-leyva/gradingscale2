package de.felixlf.gradingscale2.entities.daos

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import arrow.core.Option
import de.felixlf.gradingscale2.GradeScaleQueries
import de.felixlf.gradingscale2.RubricQueries
import de.felixlf.gradingscale2.ShareOriginQueries
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSyncExecutor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricStructureValidator
import de.felixlf.gradingscale2.entities.sharing.CopyScale
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.ShareOrigin
import de.felixlf.gradingscale2.entities.sharing.SharedCopy
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

internal class SharedCopyDaoImpl(
    private val gradeScaleQueries: GradeScaleQueries,
    private val rubricQueries: RubricQueries,
    private val shareOriginQueries: ShareOriginQueries,
    private val rubricSyncExecutor: RubricSyncExecutor,
    private val dispatcherProvider: DispatcherProvider,
) : SharedCopyDao {
    override suspend fun insert(copy: SharedCopy): Option<Unit> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                var committed = false
                shareOriginQueries.transaction {
                    afterCommit { committed = true }
                    writeScale(copy.scale, copy.origin)
                    copy.rubric?.let { insertRubric(it, copy.origin) }
                    upsert(copy.origin)
                }
                // A nested transaction that threw rolls this one back without an error of its own.
                check(committed) { "the transaction was rolled back" }
            }
        }

    private suspend fun writeScale(copyScale: CopyScale, origin: ShareOrigin) {
        when (copyScale) {
            is CopyScale.New -> insertScale(copyScale, origin)
            // There is no foreign key: without this a rubric could point to a scale which was just deleted.
            is CopyScale.Reused -> check(copyScale.scaleId in gradeScaleQueries.getAllGradeScaleIds().awaitAsList())
        }
    }

    private suspend fun insertScale(copy: CopyScale.New, origin: ShareOrigin) {
        val scale = copy.scale
        gradeScaleQueries.insertGradeScale(scale.id, scale.gradeScaleName, scale.totalPoints)
        scale.grades.forEach { grade ->
            gradeScaleQueries.insertGrade(grade.uuid, grade.namedGrade, grade.percentage, scale.id)
        }
        check(gradeScaleQueries.setGradeScaleSource(copy.sourceShareId.value, scale.id) == 1L)
        // The share of a rubric may name the share of its scale: that one gets the same place and time.
        if (copy.sourceShareId != origin.shareId) {
            shareOriginQueries.insertShareOriginIfMissing(copy.sourceShareId.value, origin.country, origin.city, origin.importedAt)
        }
    }

    private suspend fun insertRubric(rubric: Rubric, origin: ShareOrigin) {
        require(RubricStructureValidator.isValid(rubric))
        // The executor would update a stored rubric.
        check(rubricQueries.selectRubricById(rubric.id).awaitAsOneOrNull() == null)
        rubricSyncExecutor.upsertRubric(rubric)
        check(rubricQueries.setRubricSource(origin.shareId.value, rubric.id) == 1L)
    }

    private suspend fun upsert(origin: ShareOrigin) {
        shareOriginQueries.upsertShareOrigin(origin.shareId.value, origin.country, origin.city, origin.importedAt)
    }

    override fun getImportedItems(): Flow<ImmutableList<ImportedItem>> =
        combine(importedRubrics(), importedGradeScales()) { rubrics, scales -> (rubrics + scales).toImmutableList() }
            .distinctUntilChanged()

    private fun importedRubrics(): Flow<List<ImportedItem>> =
        shareOriginQueries
            .selectImportedRubrics { id, shareId, country, city, importedAt ->
                ImportedItem(SharedType.Rubrics, id, checkNotNull(shareId), country, city, importedAt)
            }.asFlow()
            .mapToList(dispatcherProvider.io)

    private fun importedGradeScales(): Flow<List<ImportedItem>> =
        shareOriginQueries
            .selectImportedGradeScales { id, shareId, country, city, importedAt ->
                ImportedItem(SharedType.GradeScales, id, checkNotNull(shareId), country, city, importedAt)
            }.asFlow()
            .mapToList(dispatcherProvider.io)
}
