package de.felixlf.gradingscale2.db

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.entities.daos.GradeMapper
import de.felixlf.gradingscale2.entities.daos.GradeScaleDaoImpl
import de.felixlf.gradingscale2.entities.daos.GradesDaoImpl
import de.felixlf.gradingscale2.entities.daos.JoinGradeScaleMapper
import de.felixlf.gradingscale2.entities.daos.rubric.RubricCriteriaSync
import de.felixlf.gradingscale2.entities.daos.rubric.RubricDaoImpl
import de.felixlf.gradingscale2.entities.daos.rubric.RubricDbMapper
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSqlReferenceValidator
import de.felixlf.gradingscale2.entities.daos.rubric.RubricSyncExecutor
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.testfixtures.RecordingDamagedDataReporter
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DamagedRowsSqlTest {

    private val reporter = RecordingDamagedDataReporter()

    @Test
    fun a_damaged_rubric_leaves_the_others_usable_and_stays_in_the_database() = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            DatabaseSchemaInitializer(driver).initSchema()
            val queries = Database(driver).rubricQueries
            val mapper = RubricDbMapper(reporter)
            val dao = RubricDaoImpl(
                queries,
                SqlTestDispatchers,
                mapper,
                RubricSyncExecutor(queries, mapper, RubricCriteriaSync(queries)),
                RubricSqlReferenceValidator(queries),
                SqlClassesDaosFactory.syncTraces(Database(driver)),
            )
            queries.insertRubric("r-bad", "Bad", null, "gs", RubricDbMapper.LEVEL_MODE_ONE_PER_GRADE, 0L)
            queries.insertCriterion("c-bad", "r-bad", null, "Half", 0.5, 0L)
            val good = Rubric("r-ok", "Ok", null, "gs", criteria = persistentListOf(Criterion("c-ok", "C", 1.0)))

            assertTrue(dao.upsertRubric(good).isSome())
            assertEquals(listOf(good), dao.getRubrics().first())
            assertNull(dao.getRubricById("r-bad").first())
            assertNotNull(dao.getRubricById("r-ok").first())

            assertTrue(dao.upsertRubric(good.copy(name = "Renamed")).isSome())
            assertEquals(listOf("Renamed"), dao.getRubrics().first().map { it.name })
            assertTrue(dao.deleteRubric("r-ok").isRight())

            assertNotNull(queries.selectRubricById("r-bad").awaitAsOneOrNull())
            assertEquals(listOf("c-bad"), queries.selectCriteriaByRubricId("r-bad").awaitAsList().map { it.id })
            assertTrue(reporter.reports.any { it.id == "r-bad" })
        }
    }

    @Test
    fun deleting_and_restoring_a_student_keeps_the_grades_of_a_damaged_rubric() = runBlocking {
        val driver = SqlClassesDaosFactory.inMemoryDriver()
        SqlClassesDaosFactory.create(driver).use { daos ->
            val rubric = Rubric("r1", "Oral", null, "gs", criteria = persistentListOf(Criterion("c1", "One", 1.0)))
            val student = Student("anna", "Anna")
            val grade = CriterionGrade("e1", "anna", "c1", "level")
            assertTrue(daos.rubricDao.upsertRubric(rubric).isSome())
            assertTrue(daos.classDao.upsertClass(SchoolClass("9b", "9b", studentIds = persistentListOf("anna")), listOf(student)).isSome())
            assertTrue(daos.evaluationDao.upsertEvaluation(Evaluation("e1", "r1", "E1", "9b", "9b", persistentListOf())).isSome())
            assertTrue(daos.gradeDao.upsertCriterionGrade(grade).isSome())
            driver.execute(null, "UPDATE criterion SET weight = 0.5 WHERE id = 'c1'", 0).await()
            assertTrue(daos.rubricDao.getRubrics().first().isEmpty())

            val deleted = assertNotNull(daos.studentDao.deleteStudent("anna").getOrNull())
            assertTrue(daos.studentDao.restoreStudent(deleted).isSome())

            assertEquals(listOf(grade), daos.gradeDao.getGradesForStudent("e1", "anna").first())
        }
    }

    @Test
    fun a_damaged_grade_scale_leaves_the_others_usable_and_stays_in_the_database() = runBlocking {
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).use { driver ->
            DatabaseSchemaInitializer(driver).initSchema()
            val queries = Database(driver).gradeScaleQueries
            val dao = GradeScaleDaoImpl(queries, SqlTestDispatchers, JoinGradeScaleMapper(reporter))
            val gradesDao = GradesDaoImpl(queries, SqlTestDispatchers, GradeMapper(reporter))
            queries.insertGradeScale("no-points", "Bad", 0.0)
            queries.insertGradeScale("bad-grade", "Bad", 10.0)
            queries.insertGrade("g-fine", "2", 0.5, "bad-grade")
            queries.insertGrade("g-bad", "1", 2.0, "bad-grade")
            val good = GradeScale("s-ok", "Ok", 10.0, persistentListOf())

            assertTrue(dao.upsertGradeScale(good).isSome())
            assertEquals(listOf(good), dao.getGradeScales().first())
            assertNull(dao.getGradeScaleById("no-points").first())
            assertNull(dao.getGradeScaleById("bad-grade").first())
            assertNull(gradesDao.getGradeById("g-bad").first())
            assertEquals(listOf("g-fine"), gradesDao.getAllGradesFromGradeScale("bad-grade").first().map { it.uuid })
            assertEquals<Set<String>?>(setOf("no-points", "bad-grade", "s-ok"), dao.getStoredGradeScaleIds().getOrNull())

            assertTrue(dao.deleteGradeScale("s-ok").isSome())
            assertEquals<Set<String>?>(setOf("no-points", "bad-grade"), dao.getStoredGradeScaleIds().getOrNull())
            assertEquals(2, queries.getAllGradesByGradeScaleId("bad-grade").awaitAsList().size)
        }
    }
}
