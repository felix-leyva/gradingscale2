package de.felixlf.gradingscale2.webmigration

import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.entities.daos.rubric.RubricDbMapper
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.store.StoredEvaluation

/**
 * Inserts the rows with the DAOs' own queries, in list order, and then makes that order (rowid) the stored order, as
 * 7.sqm does on the other platforms. Parents come first, and every parent id is the one of the containing item. Runs in
 * the caller's transaction.
 */
internal class LegacyWebWriter(
    private val database: Database,
) {
    suspend fun write(rows: LegacyWebRows) {
        rows.gradeScales.forEach { writeGradeScale(it) }
        rows.weightedGrades.forEach {
            database.weightedGradeQueries.insertWeightedGrade(id = it.uuid, percentage = it.percentage, weight = it.weight)
        }
        rows.students.forEach { database.classesQueries.insertStudent(id = it.id, name = it.name) }
        rows.classes.forEach { writeClass(it) }
        rows.rubrics.forEach { writeRubric(it) }
        rows.evaluations.forEach { writeEvaluation(it) }
        rows.criterionGrades.forEach {
            database.rubricQueries.upsertCriterionGrade(
                evaluation_id = it.evaluationId,
                student_id = it.studentId,
                criterion_id = it.criterionId,
                level_key = it.levelKey,
                exact_percent = it.exactPercent,
            )
        }
        fillSortKeys()
    }

    /** Small keys like those of an upgraded phone, so that untouched built-in scales are equal on both. */
    private suspend fun fillSortKeys() {
        database.gradeScaleQueries.fillGradeScaleSortKeys()
        database.gradeScaleQueries.fillGradeSortKeys()
        database.rubricQueries.fillRubricSortKeys()
        database.rubricQueries.fillEvaluationSortKeys()
        database.classesQueries.fillClassSortKeys()
        database.classesQueries.fillStudentSortKeys()
    }

    private suspend fun writeGradeScale(scale: LegacyGradeScale) {
        database.gradeScaleQueries.insertGradeScale(
            id = scale.id,
            grade_scale_name = scale.gradeScaleName,
            total_points = scale.totalPoints,
        )
        scale.grades.forEach { grade ->
            database.gradeScaleQueries.insertGrade(
                uuid = grade.uuid,
                named_grade = grade.namedGrade,
                percentage = grade.percentage,
                scale_id = scale.id,
            )
        }
    }

    private suspend fun writeClass(schoolClass: SchoolClass) {
        database.classesQueries.insertClass(
            id = schoolClass.id,
            name = schoolClass.name,
            archived = schoolClass.archived.toLong(),
        )
        schoolClass.studentIds.forEachIndexed { position, studentId ->
            database.classesQueries.insertClassStudent(class_id = schoolClass.id, student_id = studentId, position = position.toLong())
        }
    }

    private suspend fun writeRubric(rubric: LegacyRubric) {
        database.rubricQueries.insertRubric(
            id = rubric.id,
            name = rubric.name,
            subject = rubric.subject,
            grade_scale_id = rubric.gradeScaleId,
            level_mode_type = levelModeType(rubric.levelMode.type),
            is_draft = rubric.isDraft.toLong(),
        )
        writeCriteria(rubric)
        rubric.storedLevels().forEachIndexed { position, level ->
            database.rubricQueries.insertCustomLevel(
                rubric_id = rubric.id,
                id = level.id,
                name = level.name,
                start_percent = level.startPercent,
                position = position.toLong(),
            )
        }
        rubric.descriptors.forEach {
            database.rubricQueries.upsertDescriptor(
                rubric_id = rubric.id,
                criterion_id = it.criterionId,
                level_key = it.levelKey,
                text = it.text,
            )
        }
    }

    /** An unknown mode keeps its stored text: the reads treat that as damaged, and a later version may know it. */
    private fun levelModeType(serialName: String): String = when (serialName) {
        LegacyLevelMode.ONE_PER_GRADE -> RubricDbMapper.LEVEL_MODE_ONE_PER_GRADE
        LegacyLevelMode.CUSTOM -> RubricDbMapper.LEVEL_MODE_CUSTOM
        else -> serialName
    }

    /** Mains first: sub-criteria rows reference their parent row. */
    private suspend fun writeCriteria(rubric: LegacyRubric) {
        rubric.criteria.forEachIndexed { position, main -> writeCriterion(rubric.id, main, parentId = null, position) }
        rubric.criteria.forEach { main ->
            main.subCriteria.forEachIndexed { position, sub -> writeCriterion(rubric.id, sub, parentId = main.id, position) }
        }
    }

    private suspend fun writeCriterion(rubricId: String, criterion: LegacyCriterion, parentId: String?, position: Int) {
        database.rubricQueries.insertCriterion(
            id = criterion.id,
            rubric_id = rubricId,
            parent_id = parentId,
            name = criterion.name,
            weight = criterion.weight,
            position = position.toLong(),
        )
    }

    private suspend fun writeEvaluation(evaluation: StoredEvaluation) {
        database.rubricQueries.insertEvaluation(
            id = evaluation.id,
            rubric_id = evaluation.rubricId,
            name = evaluation.name,
            class_id = evaluation.classId,
        )
        evaluation.roster.forEach {
            database.classesQueries.appendRosterRow(
                studentId = it.studentId,
                leftClass = it.leftClass.toLong(),
                evaluationId = evaluation.id,
            )
        }
    }

    private fun Boolean.toLong(): Long = if (this) 1L else 0L
}
