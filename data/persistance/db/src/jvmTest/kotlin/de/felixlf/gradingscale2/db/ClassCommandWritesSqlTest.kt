package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.testfixtures.ClassesDaos
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Sync counts every written row as a local change (#107), so a class command writes only the rows it changes: none when
 * it changes nothing, and no other membership or roster row.
 */
internal class ClassCommandWritesSqlTest {

    @Test
    fun commands_write_only_what_they_change() = runTest {
        val driver = SqlClassesDaosFactory.inMemoryDriver()
        SqlClassesDaosFactory.create(driver).use { daos ->
            daos.seedEvaluatedClass()
            driver.recordWrites()

            daos.classDao.renameClass("class-9b", "9b")
            daos.classDao.setClassArchived("class-9b", false)
            daos.classDao.addMembers("class-9b", listOf("anna"), emptyList())
            // cem never was a member, dana left and keeps a graded roster row.
            daos.classDao.removeMembers("class-9b", listOf("cem", "dana"))
            assertEquals(emptyList(), driver.writes())

            daos.classDao.addMembers("class-9b", listOf("cem", "ben"), emptyList())
            val added = listOf("insert class_student cem", "insert evaluation_student cem")
            assertEquals(added, driver.writes())

            daos.classDao.removeMembers("class-9b", listOf("anna", "dana"))
            daos.classDao.renameClass("class-9b", "10b")
            val removed = listOf("delete class_student anna", "delete evaluation_student anna", "update school_class class-9b")
            assertEquals(added + removed, driver.writes())
        }
    }

    /** Class 9b of anna and ben with one evaluation, in which dana is a graded leaver; cem is only a student. */
    private suspend fun ClassesDaos.seedEvaluatedClass() {
        val criteria = persistentListOf(Criterion(id = "c1", name = "Content", weight = 1.0))
        assertTrue(rubricDao.upsertRubric(Rubric(id = "r1", name = "Essay", gradeScaleId = "scale", criteria = criteria)).isSome())
        assertTrue(studentDao.upsertStudents(listOf(Student("cem", "Cem"))).isSome())
        assertTrue(seedClass("class-9b", "9b", Student("anna", "Anna"), Student("ben", "Ben"), Student("dana", "Dana")).isSome())
        assertTrue(evaluationDao.upsertEvaluation(Evaluation("e1", "r1", "E1", classId = "class-9b")).isSome())
        assertTrue(gradeDao.upsertCriterionGrade(CriterionGrade("e1", "dana", "c1", "level")).isSome())
        assertTrue(classDao.removeMembers("class-9b", listOf("dana")).isSome())
    }

    private suspend fun JdbcSqliteDriver.recordWrites() {
        execute(null, "CREATE TABLE write_log(entry TEXT NOT NULL)", 0).await()
        val tables = listOf("school_class" to "id", "class_student" to "student_id", "evaluation_student" to "student_id")
        tables.forEach { (table, key) ->
            listOf("insert" to "NEW", "update" to "NEW", "delete" to "OLD").forEach { (operation, row) ->
                execute(
                    null,
                    "CREATE TRIGGER log_${operation}_$table AFTER ${operation.uppercase()} ON $table " +
                        "BEGIN INSERT INTO write_log VALUES ('$operation $table ' || $row.$key); END",
                    0,
                ).await()
            }
        }
    }

    private suspend fun JdbcSqliteDriver.writes(): List<String> = executeQuery(
        identifier = null,
        sql = "SELECT entry FROM write_log ORDER BY rowid",
        // The JDBC driver is synchronous, so cursor.next() is always an immediate QueryResult.Value.
        mapper = { cursor -> QueryResult.Value(generateSequence { if (cursor.next().value) cursor.getString(0) else null }.toList()) },
        parameters = 0,
    ).await()
}
