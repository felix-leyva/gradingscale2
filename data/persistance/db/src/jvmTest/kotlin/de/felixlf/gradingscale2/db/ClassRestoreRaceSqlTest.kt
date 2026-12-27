package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.SqlDriver
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The undo of a class deletion must check that the id is free inside its own transaction (#111): after an earlier check,
 * a class that comes back in between would be overwritten with the old snapshot.
 */
internal class ClassRestoreRaceSqlTest {

    @Test
    fun a_class_that_comes_back_right_before_the_restore_transaction_is_kept() = runTest {
        val database = SqlClassesDaosFactory.inMemoryDriver()
        val driver = BeforeTransactionDriver(database)
        SqlClassesDaosFactory.create(driver).use { daos ->
            assertTrue(daos.studentDao.upsertStudents(listOf(Student("anna", "Anna"), Student("ben", "Ben"))).isSome())
            driver.beforeNextTransaction = { database.insertClassWithMember("class-9b", "New 9b", "ben") }

            val restored = daos.classDao.restoreClass(SchoolClass("class-9b", "Old 9b", studentIds = persistentListOf("anna")))

            assertTrue(restored.isNone())
            val stored = SchoolClass("class-9b", "New 9b", studentIds = persistentListOf("ben"))
            assertEquals(stored, daos.classDao.getClassById("class-9b").first())
        }
    }

    private fun SqlDriver.insertClassWithMember(classId: String, name: String, studentId: String) {
        execute(null, "INSERT INTO school_class (id, name, archived, sort_key) VALUES ('$classId', '$name', 0, 1)", 0)
        execute(null, "INSERT INTO class_student (class_id, student_id, position) VALUES ('$classId', '$studentId', 0)", 0)
    }
}
