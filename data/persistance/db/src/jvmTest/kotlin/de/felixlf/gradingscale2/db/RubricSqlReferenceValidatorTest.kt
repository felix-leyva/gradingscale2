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
            val classes = Database(driver).classesQueries
            val syncExecutor = RubricSyncExecutor(queries, RubricDbMapper { _, _, _ -> }, RubricCriteriaSync(queries))
            syncExecutor.upsertRubric(rubric("r-dist", "d-"))
            syncExecutor.upsertRubric(rubric("r-1", "c-"))
            listOf("st-dist" to "Dist", "st-1" to "Lena", "st-left" to "Leo", "st-new" to "Nia").forEach { (id, name) ->
                classes.insertStudent(id = id, name = name)
            }
            classes.insertClass(id = "class-1", name = "9b", archived = 0L)
            classes.insertClassStudent(class_id = "class-1", student_id = "st-1", position = 0L)
            // st-new is a member who is not on the roster yet: impossible through the DAOs, set up directly.
            classes.insertClassStudent(class_id = "class-1", student_id = "st-new", position = 1L)
            queries.insertEvaluation(id = "ev-dist", rubric_id = "r-dist", name = "Dist", class_id = "class-1")
            queries.insertEvaluation(id = "ev-1", rubric_id = "r-1", name = "Exam", class_id = "class-1")
            driver.execute(
                null,
                "INSERT INTO evaluation_student (evaluation_id, student_id, position, left_class) " +
                    "VALUES ('ev-dist', 'st-dist', 0, 0), ('ev-1', 'st-1', 0, 0), ('ev-1', 'st-left', 1, 1)",
                0,
            ).await()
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

    @Test
    fun grades_accepted_for_leavers_rejected_for_non_roster() = withSeededDatabase { sut ->
        assertTrue(sut.isValidGradeTarget(CriterionGrade("ev-1", "st-left", "c-leaf", "1")))
        assertFalse(sut.isValidGradeTarget(CriterionGrade("ev-1", "st-new", "c-leaf", "1")))
    }
}
