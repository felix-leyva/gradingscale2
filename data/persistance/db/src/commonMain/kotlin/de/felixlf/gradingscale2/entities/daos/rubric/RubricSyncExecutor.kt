package de.felixlf.gradingscale2.entities.daos.rubric

import de.felixlf.gradingscale2.RubricQueries
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.ImmutableList

/**
 * Writes or deletes a whole rubric aggregate. Callers validate the rubric beforehand, and run it in one transaction, so
 * that readers never observe a rubric whose criteria, levels and descriptors disagree: the DAO through [upsertRubric] and
 * [deleteRubric], the sync store in its own transaction, in which no other may be opened.
 */
internal class RubricSyncExecutor(
    private val rubricQueries: RubricQueries,
    private val mapper: RubricDbMapper,
    private val criteriaSync: RubricCriteriaSync,
) {
    suspend fun upsertRubric(rubric: Rubric) = rubricQueries.transaction { writeRubric(rubric) }

    suspend fun deleteRubric(rubricId: String): Long = rubricQueries.transactionWithResult { removeRubric(rubricId) }

    suspend fun writeRubric(rubric: Rubric) {
        upsertRubricRow(rubric)
        criteriaSync.syncCriteria(rubric)
        replaceCustomLevels(rubric)
        insertDescriptors(rubric)
    }

    /** The number of deleted rubrics. */
    suspend fun removeRubric(rubricId: String): Long {
        rubricQueries.deleteGradesForRubric(rubricId)
        rubricQueries.deleteStudentsByRubricId(rubricId)
        rubricQueries.deleteEvaluationsByRubricId(rubricId)
        rubricQueries.deleteDescriptorsByRubricId(rubricId)
        rubricQueries.deleteCustomLevelsByRubricId(rubricId)
        rubricQueries.deleteSubCriteriaByRubricId(rubricId)
        rubricQueries.deleteCriteriaByRubricId(rubricId)
        return rubricQueries.deleteRubricById(rubricId)
    }

    private suspend fun upsertRubricRow(rubric: Rubric) {
        val levelModeType = mapper.levelModeType(rubric.levelMode)
        val isDraftLong = if (rubric.isDraft) 1L else 0L
        val updatedRows = rubricQueries.updateRubric(
            name = rubric.name,
            subject = rubric.subject,
            grade_scale_id = rubric.gradeScaleId,
            level_mode_type = levelModeType,
            is_draft = isDraftLong,
            id = rubric.id,
        )
        if (updatedRows == 0L) {
            rubricQueries.insertRubric(
                id = rubric.id,
                name = rubric.name,
                subject = rubric.subject,
                grade_scale_id = rubric.gradeScaleId,
                level_mode_type = levelModeType,
                is_draft = isDraftLong,
            )
        }
    }

    private suspend fun replaceCustomLevels(rubric: Rubric) {
        rubricQueries.deleteCustomLevelsByRubricId(rubric.id)
        storedLevels(rubric).forEachIndexed { index, level ->
            rubricQueries.insertCustomLevel(
                rubric_id = rubric.id,
                id = level.id,
                name = level.name,
                start_percent = level.startPercent,
                position = index.toLong(),
            )
        }
    }

    /** One table for both, because a rubric never has both ([RubricDbMapper] tells them apart by the level mode). */
    private fun storedLevels(rubric: Rubric): ImmutableList<CustomLevel> = when (val levelMode = rubric.levelMode) {
        LevelMode.OnePerGrade -> rubric.deletedScaleLevels
        is LevelMode.Custom -> levelMode.levels
    }

    private suspend fun insertDescriptors(rubric: Rubric) {
        rubric.descriptors
            .filter { it.criterionId in rubric.leafCriterionIds }
            .forEach { descriptor ->
                rubricQueries.upsertDescriptor(
                    rubric_id = rubric.id,
                    criterion_id = descriptor.criterionId,
                    level_key = descriptor.levelKey,
                    text = descriptor.text,
                )
            }
    }
}
