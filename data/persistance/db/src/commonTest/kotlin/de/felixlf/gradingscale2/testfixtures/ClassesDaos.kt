package de.felixlf.gradingscale2.testfixtures

import arrow.core.Option
import arrow.core.raise.option
import de.felixlf.gradingscale2.entities.daos.CriterionGradeDao
import de.felixlf.gradingscale2.entities.daos.EvaluationDao
import de.felixlf.gradingscale2.entities.daos.RubricDao
import de.felixlf.gradingscale2.entities.daos.SchoolClassDao
import de.felixlf.gradingscale2.entities.daos.StudentDao
import de.felixlf.gradingscale2.entities.daos.TransitionalEvaluationClassDao
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.toPersistentList

/** Every rubric/classes DAO of one backend, so the shared contract suite runs unchanged against SQL and KStore. */
internal class ClassesDaos(
    val rubricDao: RubricDao,
    val evaluationDao: EvaluationDao,
    val gradeDao: CriterionGradeDao,
    val studentDao: StudentDao,
    val classDao: SchoolClassDao,
    val transitionalDao: TransitionalEvaluationClassDao,
    private val onClose: () -> Unit = {},
    /** Rows that break a foreign key (SQL: PRAGMA foreign_key_check); KStore has no foreign keys, so 0. */
    val foreignKeyViolations: suspend () -> Int = { 0 },
) : AutoCloseable {
    override fun close() = onClose()

    /** Upserts [students] (renaming existing ids) and makes them exactly the members of [classId]. */
    suspend fun seedClass(classId: String, name: String, vararg students: Student): Option<Unit> = option {
        if (students.isNotEmpty()) studentDao.upsertStudents(students.toList()).bind()
        classDao.upsertClass(SchoolClass(id = classId, name = name, studentIds = students.map { it.id }.toPersistentList())).bind()
    }

    /**
     * The pre-classes shape used by older suites: one evaluation with its own class 'class-<id>' holding [students], so
     * the roster equals the old per-evaluation student list.
     */
    suspend fun seedEvaluation(id: String, rubricId: String, name: String, vararg students: Student): Option<Unit> = option {
        seedClass(ownClassId(id), "", *students).bind()
        evaluationDao.upsertEvaluation(Evaluation(id = id, rubricId = rubricId, name = name, classId = ownClassId(id))).bind()
    }

    companion object {
        fun ownClassId(evaluationId: String): String = "class-$evaluationId"
    }
}
