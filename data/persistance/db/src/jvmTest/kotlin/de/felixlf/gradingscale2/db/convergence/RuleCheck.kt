package de.felixlf.gradingscale2.db.convergence

import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.SyncWorld
import kotlinx.coroutines.flow.first

/** The rules of the app inside one database. The queries are not those of the engine, whose repairs they have to judge. */
internal object RuleCheck {
    private val brokenRules = listOf(
        Check.ROSTER_IS_CLASS to
            "SELECT evaluation_id, student_id, 'not in the class' AS problem FROM evaluation_student AS roster WHERE left_class = 0 " +
            "AND student_id NOT IN (SELECT student_id FROM class_student WHERE class_id = " +
            "(SELECT class_id FROM evaluation WHERE id = roster.evaluation_id))",
        Check.ROSTER_IS_CLASS to
            "SELECT evaluation.id, student_id, 'not on the roster' AS problem FROM evaluation JOIN class_student USING (class_id) " +
            "WHERE student_id NOT IN (SELECT student_id FROM evaluation_student WHERE evaluation_id = evaluation.id AND left_class = 0)",
        Check.GRADES_FIT_RUBRIC to
            "SELECT evaluation_id, student_id, criterion_id, 'not on the roster' AS problem FROM criterion_grade AS graded " +
            "WHERE student_id NOT IN (SELECT student_id FROM evaluation_student WHERE evaluation_id = graded.evaluation_id)",
        Check.GRADES_FIT_RUBRIC to
            "SELECT evaluation_id, student_id, criterion_id, 'no leaf of its rubric' AS problem FROM criterion_grade AS graded " +
            "WHERE criterion_id NOT IN (SELECT id FROM criterion WHERE rubric_id = " +
            "(SELECT rubric_id FROM evaluation WHERE id = graded.evaluation_id)) " +
            "OR criterion_id IN (SELECT parent_id FROM criterion WHERE parent_id IS NOT NULL)",
        Check.LEVELS_KEPT to
            "SELECT id, grade_scale_id FROM rubric WHERE level_mode_type = 'ONE_PER_GRADE' " +
            "AND grade_scale_id NOT IN (SELECT id FROM grade_scale) AND id NOT IN (SELECT rubric_id FROM custom_level)",
        Check.FOREIGN_KEYS to "PRAGMA foreign_key_check",
    )

    suspend fun problems(world: SyncWorld): List<ConvergenceProblem> = brokenRules.flatMap { (check, query) ->
        world.driver.rows(query).map { ConvergenceProblem(check, "${world.deviceId} $it") }
    } + unreadableRubrics(world)

    private suspend fun unreadableRubrics(world: SyncWorld): List<ConvergenceProblem> {
        val stored = world.driver.rows("SELECT id FROM rubric").map { it.getValue("id")!! }.toSet()
        val loaded = world.daos.rubricDao.getRubrics().first().map { it.id }.toSet()
        val problem = ConvergenceProblem(Check.RUBRICS_LOAD, "${world.deviceId} stored $stored, loaded $loaded")
        return if (stored == loaded) emptyList() else listOf(problem)
    }
}
