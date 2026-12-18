package de.felixlf.gradingscale2.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.entities.daos.rubric.RubricCriteriaSync
import de.felixlf.gradingscale2.entities.daos.rubric.RubricDbMapper
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSqlReferenceValidator
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSyncExecutor
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.runBlocking
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RubricSqlReferenceValidatorTest {

    private fun rubric(
        id: String,
        prefix: String,
    ) = Rubric(
        id = id,
        name = id,
        gradeScaleId = "de",
        criteria = persistentListOf(
            Criterion("${prefix}leaf", "Leaf", 0.5),
            Criterion("${prefix}parent", "Parent", 0.5, persistentListOf(Criterion("${prefix}sub", "Sub", 1.0))),
        ),
    )

    private fun withSeededDatabase(block: suspend (RubricSqlReferenceValidator) -> Unit) = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties().apply { put("foreign_keys", "true") }).use { driver ->
            DatabaseSchemaInitializer(driver).initSchema()
            val queries = Database(driver).rubricQueries
            val syncExecutor = RubricSyncExecutor(queries, RubricDbMapper(), RubricCriteriaSync(queries))
            syncExecutor.upsertRubric(rubric("r-dist", "d-"))
            syncExecutor.upsertRubric(rubric("r-1", "c-"))
            queries.insertEvaluation(id = "ev-dist", rubric_id = "r-dist", name = "Dist", group_name = "")
            queries.insertEvaluation(id = "ev-1", rubric_id = "r-1", name = "Exam", group_name = "")
            queries.insertEvaluationStudent(evaluation_id = "ev-dist", student_id = "st-dist", name = "Dist", position = 0)
            queries.insertEvaluationStudent(evaluation_id = "ev-1", student_id = "st-1", name = "Lena", position = 0)
            block(RubricSqlReferenceValidator(queries))
        }
    }

    @Test
    fun isLeafCriterionOfRubric_accepts_leaf_mains_and_subs_of_the_same_rubric_only() = withSeededDatabase { sut ->
        assertTrue(sut.isLeafCriterionOfRubric("r-1", "c-leaf"))
        assertTrue(sut.isLeafCriterionOfRubric("r-1", "c-sub"))
        assertFalse(sut.isLeafCriterionOfRubric("r-1", "c-parent"))
        assertFalse(sut.isLeafCriterionOfRubric("r-1", "d-leaf"))
        assertFalse(sut.isLeafCriterionOfRubric("r-1", "missing"))
        assertFalse(sut.isLeafCriterionOfRubric("missing", "c-leaf"))
    }

    @Test
    fun isValidGradeTarget_requires_existing_evaluation_enrolled_student_and_leaf_of_its_rubric() = withSeededDatabase { sut ->
        assertTrue(sut.isValidGradeTarget(CriterionGrade("ev-1", "st-1", "c-leaf", "1")))
        assertTrue(sut.isValidGradeTarget(CriterionGrade("ev-1", "st-1", "c-sub", "1")))

        assertFalse(sut.isValidGradeTarget(CriterionGrade("missing", "st-1", "c-leaf", "1")))
        assertFalse(sut.isValidGradeTarget(CriterionGrade("ev-1", "st-dist", "c-leaf", "1")))
        assertFalse(sut.isValidGradeTarget(CriterionGrade("ev-1", "st-1", "c-parent", "1")))
        assertFalse(sut.isValidGradeTarget(CriterionGrade("ev-1", "st-1", "d-leaf", "1")))
    }
}
