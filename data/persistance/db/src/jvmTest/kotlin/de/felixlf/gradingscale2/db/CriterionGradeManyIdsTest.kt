package de.felixlf.gradingscale2.db

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.cash.turbine.test
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.testfixtures.ClassesDaos
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.sql.SQLException
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** The database here allows 999 values per statement, like SQLite on old Android versions. */
class CriterionGradeManyIdsTest {

    private val allIds = (0 until 1_000).map { "ev-${it.toString().padStart(4, '0')}" }

    /** Sorts between the asked ids, so a query without its filter would show it. */
    private val notAskedId = "ev-0500-not-asked"

    private fun limitedDriver(): JdbcSqliteDriver = JdbcSqliteDriver(
        JdbcSqliteDriver.IN_MEMORY,
        Properties().apply {
            put("foreign_keys", "true")
            put("limit_variable_number", "999")
        },
    )

    private fun gradeOf(evaluationId: String, levelKey: String = "g1") = CriterionGrade(evaluationId, "st-1", "c-1", levelKey)

    private suspend fun ClassesDaos.seedOneGradePerEvaluation() {
        val rubric = Rubric("r-1", "Oral exam", gradeScaleId = "de", criteria = persistentListOf(Criterion("c-1", "Content", 1.0)))
        assertTrue(rubricDao.upsertRubric(rubric).isSome())
        assertTrue(seedClass("class-9b", "9b", Student("st-1", "Lena")).isSome())
        (allIds + notAskedId).forEach { id ->
            assertTrue(evaluationDao.upsertEvaluation(Evaluation(id, "r-1", id, classId = "class-9b")).isSome())
            assertTrue(gradeDao.upsertCriterionGrade(gradeOf(id)).isSome())
        }
    }

    @Test
    fun reads_the_grades_of_any_number_of_evaluations_in_key_order() = runBlocking {
        val driver = limitedDriver()
        SqlClassesDaosFactory.create(driver).use { daos ->
            daos.seedOneGradePerEvaluation()
            assertFailsWith<SQLException>("the limit of the test database is on") {
                Database(driver).rubricQueries.selectGradesForEvaluations(allIds).awaitAsList()
            }

            listOf(0, 1, 999, 1_000).forEach { count ->
                val ids = allIds.takeLast(count)
                assertEquals(ids.map { gradeOf(it) }, daos.gradeDao.getGradesForEvaluations(ids.reversed()).first(), "$count ids")
            }
        }
    }

    @Test
    fun double_ids_give_each_grade_once() = runBlocking {
        SqlClassesDaosFactory.create(limitedDriver()).use { daos ->
            daos.seedOneGradePerEvaluation()

            assertEquals(allIds.map { gradeOf(it) }, daos.gradeDao.getGradesForEvaluations(allIds + allIds).first())
        }
    }

    @Test
    fun a_grade_written_in_either_block_gives_one_new_value() = runBlocking {
        SqlClassesDaosFactory.create(limitedDriver()).use { daos ->
            daos.seedOneGradePerEvaluation()

            daos.gradeDao.getGradesForEvaluations(allIds).test {
                assertEquals(allIds.map { gradeOf(it) }, awaitItem())

                assertTrue(daos.gradeDao.upsertCriterionGrade(gradeOf(allIds.last(), "g2")).isSome())
                val lastChanged = allIds.dropLast(1).map { gradeOf(it) } + gradeOf(allIds.last(), "g2")
                assertEquals(lastChanged, awaitItem())

                assertTrue(daos.gradeDao.upsertCriterionGrade(gradeOf(allIds.first(), "g3")).isSome())
                assertEquals(listOf(gradeOf(allIds.first(), "g3")) + lastChanged.drop(1), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
        }
    }
}
