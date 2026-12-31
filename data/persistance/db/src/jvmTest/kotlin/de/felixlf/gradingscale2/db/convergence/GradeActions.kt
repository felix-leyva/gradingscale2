package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade

internal object GradeActions {
    val all = listOf(
        TeacherAction("enter a grade", weight = 20) { enter() },
        TeacherAction("clear a grade", weight = 5) { clear() },
    )

    private suspend fun TeacherAtDevice.enter(): String? {
        val evaluation = pick("evaluation") ?: return null
        val pupil = choices.pick(gradedOrPresent(evaluation)) ?: return null
        val rubric = rubricOf(evaluation) ?: return null
        val criterion = choices.pick(rubric.leafCriterionIds.sorted()) ?: return null
        val level = choices.pick(levelKeys(rubric)) ?: return null
        val grade = CriterionGrade(evaluation, pupil, criterion, level, choices.newPercent())
        save { daos.gradeDao.upsertCriterionGrade(grade) }
        return "$evaluation $pupil $criterion $level ${grade.exactPercent}"
    }

    private suspend fun TeacherAtDevice.clear(): String? {
        val cells = StoredTables.of(world).gradeValues.keys.map { it.components }.sortedBy { it.joinToString("~") }
        val (evaluation, pupil, criterion) = choices.pick(cells) ?: return null
        save(LossReason.GRADE_CLEARED) { daos.gradeDao.deleteCriterionGrade(evaluation, pupil, criterion) }
        return "$evaluation $pupil $criterion"
    }

    /** Someone who left the class is still on the screen while graded. */
    private suspend fun TeacherAtDevice.gradedOrPresent(evaluation: String) = column(
        "SELECT student_id FROM evaluation_student WHERE evaluation_id = '$evaluation' AND (left_class = 0 OR student_id IN " +
            "(SELECT student_id FROM criterion_grade WHERE evaluation_id = '$evaluation')) ORDER BY student_id",
    )
}
