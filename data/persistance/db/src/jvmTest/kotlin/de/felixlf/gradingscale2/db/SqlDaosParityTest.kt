package de.felixlf.gradingscale2.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import arrow.core.some
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.entities.daos.GradeMapper
import de.felixlf.gradingscale2.entities.daos.GradeScaleDaoImpl
import de.felixlf.gradingscale2.entities.daos.GradesDaoImpl
import de.felixlf.gradingscale2.entities.daos.JoinGradeScaleMapper
import de.felixlf.gradingscale2.entities.daos.weightedgrade.DbToWeightedGradeMapperImpl
import de.felixlf.gradingscale2.entities.daos.weightedgrade.WeightedGradeDaoImpl
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Behaviour the web app's former DAOs had tests for and the SQL tests did not cover yet. */
class SqlDaosParityTest {

    private fun sqlTest(block: suspend (Database, JdbcSqliteDriver) -> Unit) = runBlocking {
        val driver = SqlClassesDaosFactory.inMemoryDriver()
        SqlClassesDaosFactory.create(driver).use { block(Database(driver), driver) }
    }

    @Test
    fun a_grade_moved_to_another_scale_leaves_the_old_one_and_takes_the_new_name() = sqlTest { database, _ ->
        val scaleDao = GradeScaleDaoImpl(database.gradeScaleQueries, SqlTestDispatchers, JoinGradeScaleMapper { _, _, _ -> })
        val gradesDao = GradesDaoImpl(database.gradeScaleQueries, SqlTestDispatchers, GradeMapper { _, _, _ -> })
        val grade = Grade("A", 0.9, "a", "Scale A", "g-1")
        assertTrue(scaleDao.upsertGradeScale(GradeScale("a", "Scale A", 10.0, persistentListOf(grade))).isSome())
        assertTrue(scaleDao.upsertGradeScale(GradeScale("b", "Scale B", 20.0, persistentListOf())).isSome())

        assertTrue(gradesDao.upsertGrade(grade.copy(namedGrade = "A+", idOfGradeScale = "b", nameOfScale = "Stale")).isSome())

        assertTrue(gradesDao.getAllGradesFromGradeScale("a").first().isEmpty())
        assertEquals(listOf(Grade("A+", 0.9, "b", "Scale B", "g-1")), gradesDao.getAllGradesFromGradeScale("b").first())
    }

    @Test
    fun weighted_grades_are_added_replaced_and_deleted() = sqlTest { database, _ ->
        val dao = WeightedGradeDaoImpl(DbToWeightedGradeMapperImpl(), database.weightedGradeQueries, SqlTestDispatchers)
        val distractor = WeightedGrade(0.2, 1.0, "w-0")

        assertEquals(1L.some(), dao.upsertWeightedGrade(distractor))
        assertEquals(1L.some(), dao.upsertWeightedGrade(WeightedGrade(0.5, 1.0, "w-1")))
        assertEquals(1L.some(), dao.upsertWeightedGrade(WeightedGrade(0.75, 3.0, "w-1")))

        assertEquals(listOf(distractor, WeightedGrade(0.75, 3.0, "w-1")), dao.getAllWeightedGrades().first())
        assertTrue(dao.deleteWeightedGrade("w-1").isSome())
        assertTrue(dao.deleteWeightedGrade("w-1").isNone())
        assertEquals(listOf(distractor), dao.getAllWeightedGrades().first())
    }

    @Test
    fun a_saved_rubric_keeps_only_leaf_descriptors_under_its_own_id_last_one_winning() = runBlocking {
        SqlClassesDaosFactory.create().use { daos ->
            val sub = Criterion("c-sub", "Sub", 1.0)
            val rubric = Rubric(
                id = "r1",
                name = "R",
                gradeScaleId = "gs",
                criteria = persistentListOf(
                    Criterion("c-leaf", "Leaf", 0.5),
                    Criterion("c-parent", "Parent", 0.5, persistentListOf(sub)),
                ),
                descriptors = persistentListOf(
                    Descriptor("other", "c-sub", "2", "Sub"),
                    Descriptor("r1", "c-parent", "1", "Not a leaf"),
                    Descriptor("r1", "c-leaf", "2", "Second"),
                    Descriptor("r1", "c-leaf", "1", "First"),
                    Descriptor("r1", "c-leaf", "1", "First, last wins"),
                ),
            )

            assertTrue(daos.rubricDao.upsertRubric(rubric).isSome())

            assertEquals(
                listOf(
                    Descriptor("r1", "c-leaf", "1", "First, last wins"),
                    Descriptor("r1", "c-leaf", "2", "Second"),
                    Descriptor("r1", "c-sub", "2", "Sub"),
                ),
                daos.rubricDao.getDescriptorsForRubric("r1").first(),
            )
        }
    }

    @Test
    fun deleting_what_is_not_there_is_no_failure_for_grades_and_descriptors() = runBlocking {
        SqlClassesDaosFactory.create().use { daos ->
            assertTrue(daos.gradeDao.deleteCriterionGrade("e", "s", "c").isSome())
            assertTrue(daos.gradeDao.deleteGradesForCriteria(emptyList()).isSome())
            assertTrue(daos.rubricDao.deleteDescriptorsForCriterion("r", "c").isSome())
        }
    }
}
