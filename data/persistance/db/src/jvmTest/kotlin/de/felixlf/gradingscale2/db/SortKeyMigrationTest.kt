package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.entities.daos.GradeMapper
import de.felixlf.gradingscale2.entities.daos.GradeScaleDaoImpl
import de.felixlf.gradingscale2.entities.daos.GradesDaoImpl
import de.felixlf.gradingscale2.entities.daos.JoinGradeScaleMapper
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.store.LegacyClassesFixture
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 7.sqm on real data: every list of a teacher has the order it had before. The ids are in no order, so that a list which
 * lost its order shows. Android upgrades with foreign keys off, the other platforms with them on.
 */
class SortKeyMigrationTest {

    private fun upgradeTest(versions: LongRange, block: suspend (driver: JdbcSqliteDriver, version: Long, case: String) -> Unit) =
        versions.forEach { version ->
            listOf(false, true).forEach { foreignKeys ->
                runBlocking {
                    OldDatabase.create(version, foreignKeys).use { block(it, version, "from $version, foreignKeys=$foreignKeys") }
                }
            }
        }

    @Test
    fun grade_scales_and_grades_keep_their_order() = upgradeTest(1L..7L) { driver, _, case ->
        storeScales(driver)
        val scalesBefore = driver.rows("SELECT id FROM grade_scale ORDER BY rowid").map { it.getValue("id")!! }
        val gradesBefore = driver.rows(
            "SELECT grade.uuid FROM grade_scale JOIN grade ON grade.scale_id = grade_scale.id ORDER BY grade_scale.rowid, grade.rowid",
        ).map { it.getValue("uuid")!! }
        assertEquals(listOf("m", "z", "a", "k"), scalesBefore)
        assertEquals(listOf("g-m", "g-a", "g-q", "g-z", "g-c", "g-b"), gradesBefore)

        DatabaseSchemaInitializer(driver).initSchema()

        val queries = Database(driver).gradeScaleQueries
        val scaleDao = GradeScaleDaoImpl(queries, SqlTestDispatchers, JoinGradeScaleMapper { _, _, _ -> })
        val gradesDao = GradesDaoImpl(queries, SqlTestDispatchers, GradeMapper { _, _, _ -> })
        val scales = scaleDao.getGradeScales().first()
        assertEquals(scalesBefore, scales.map { it.id }, case)
        assertEquals(gradesBefore, scales.flatMap { scale -> scale.grades.map { it.uuid } }, case)
        assertEquals(gradesBefore.take(4), scaleDao.getGradeScaleById("m").first()?.grades?.map { it.uuid }, case)
        assertEquals(gradesBefore.take(4), gradesDao.getAllGradesFromGradeScale("m").first().map { it.uuid }, case)
        driver.assertUpgraded(listOf("grade_scale", "grade"), case)
    }

    @Test
    fun rubrics_classes_students_and_evaluations_keep_their_order() = upgradeTest(5L..7L) { driver, _, case ->
        storeClasses(driver)
        val rubrics = driver.rows("SELECT id FROM rubric ORDER BY rowid").map { it.getValue("id")!! }
        val students = driver.rows("SELECT id FROM student ORDER BY rowid").map { it.getValue("id")!! }
        val classes = driver.rows(
            "SELECT school_class.id, class_student.student_id FROM school_class " +
                "LEFT JOIN class_student ON class_student.class_id = school_class.id ORDER BY school_class.rowid, class_student.position",
        ).idsByParent()
        val evaluations = driver.rows(
            "SELECT evaluation.id, evaluation_student.student_id FROM evaluation " +
                "LEFT JOIN evaluation_student ON evaluation_student.evaluation_id = evaluation.id " +
                "LEFT JOIN student ON student.id = evaluation_student.student_id ORDER BY evaluation.rowid, student.rowid",
        ).idsByParent()
        assertEquals(listOf("r-m", "r-z", "r-a"), rubrics)
        assertEquals(listOf("s-m", "s-z", "s-a", "s-k"), students)
        assertEquals(listOf("k-m" to listOf("s-a", "s-m", "s-z"), "k-z" to emptyList(), "k-a" to listOf("s-k")), classes)
        val namesakes = listOf("s-m", "s-z", "s-a")
        assertEquals(listOf("e-m" to namesakes, "e-z" to listOf("s-k"), "e-a" to namesakes), evaluations)

        DatabaseSchemaInitializer(driver).initSchema()

        val daos = SqlClassesDaosFactory.create(driver, initializeSchema = false)
        assertEquals(rubrics, daos.rubricDao.getRubrics().first().map { it.id }, case)
        assertEquals(students, daos.studentDao.getAllStudents().first().map { it.id }, case)
        assertEquals(classes, daos.classDao.getAllClasses().first().map { it.id to it.studentIds.toList() }, case)
        assertEquals(
            evaluations,
            daos.evaluationDao.getAllEvaluations().first().map { stored -> stored.id to stored.students.map { it.student.id } },
            case,
        )
        assertEquals(
            listOf("e-m", "e-a"),
            daos.evaluationDao.getEvaluationsByRubricId("r-m").first().map { it.id },
            case,
        )
        assertEquals(
            namesakes,
            daos.evaluationDao.getEvaluationById("e-a").first()?.students?.map { it.student.id },
            case,
        )
        driver.assertUpgraded(SORTED_TABLES, case)
    }

    /** Classes and students are first made by 4.sqm here; "a-late" is an evaluation with an id before all others. */
    @Test
    fun data_from_before_the_classes_keeps_its_order() = upgradeTest(4L..4L) { driver, _, case ->
        OldClassesWorld.store(driver)
        driver.sql("INSERT INTO rubric (id, name, grade_scale_id, level_mode_type) VALUES ('a-rubric', 'Late', 'de', 'ONE_PER_GRADE')")
        driver.sql("INSERT INTO criterion (id, rubric_id, name, weight, position) VALUES ('a-c', 'a-rubric', 'C', 1.0, 0)")
        driver.sql("INSERT INTO evaluation (id, rubric_id, name, group_name) VALUES ('a-late', 'a-rubric', 'Late', 'Late')")
        driver.sql("INSERT INTO evaluation_student (evaluation_id, student_id, name, position) VALUES ('a-late', 'x', 'Anna', 0)")

        DatabaseSchemaInitializer(driver).initSchema()

        val daos = SqlClassesDaosFactory.create(driver, initializeSchema = false)
        val lateClass = SchoolClass("class-a-late", "Late", studentIds = persistentListOf("a-late/x"))
        val students = LegacyClassesFixture.expectedStudents + Student("a-late/x", "Anna")
        assertEquals(listOf("r1", "a-rubric"), daos.rubricDao.getRubrics().first().map { it.id }, case)
        assertEquals(LegacyClassesFixture.expectedClasses + lateClass, daos.classDao.getAllClasses().first(), case)
        assertEquals(students, daos.studentDao.getAllStudents().first(), case)
        val rosters = LegacyClassesFixture.expectedRosters + ("a-late" to listOf("a-late/x"))
        assertEquals(
            rosters.mapValues { (_, roster) -> students.filter { it.id in roster } }.toList(),
            daos.evaluationDao.getAllEvaluations().first().map { stored -> stored.id to stored.students.map { it.student } },
            case,
        )
        driver.assertUpgraded(SORTED_TABLES - setOf("grade_scale", "grade"), case)
    }

    /** Deleted rows leave gaps in rowid, "g-z" was edited (which moved it to the end) and has the percentage of "g-m". */
    private suspend fun storeScales(driver: SqlDriver) {
        listOf("m", "gone", "z", "a", "k").forEach {
            driver.sql("INSERT INTO grade_scale (id, grade_scale_name) VALUES ('$it', 'Scale $it')")
        }
        listOf(
            "('g-m', 'Middle', 0.5, 'm')",
            "('g-z', 'Low', 0.2, 'm')",
            "('g-gone', 'Gone', 0.1, 'gone')",
            "('g-c', 'Pass', 0.4, 'z')",
            "('g-a', 'High', 0.9, 'm')",
            "('g-b', 'Fail', 0.0, 'a')",
            "('g-q', 'Lowest', 0.0, 'm')",
        ).forEach { driver.sql("INSERT INTO grade (uuid, named_grade, percentage, scale_id) VALUES $it") }
        driver.sql("DELETE FROM grade WHERE uuid = 'g-gone'")
        driver.sql("DELETE FROM grade_scale WHERE id = 'gone'")
        driver.sql("INSERT OR REPLACE INTO grade (uuid, named_grade, percentage, scale_id) VALUES ('g-z', 'Also middle', 0.5, 'm')")
    }

    /** Three students with one name; the class lists them in another order than they were created. */
    private suspend fun storeClasses(driver: SqlDriver) {
        storeScales(driver)
        listOf("r-m", "r-gone", "r-z", "r-a").forEach {
            driver.sql("INSERT INTO rubric (id, name, grade_scale_id, level_mode_type) VALUES ('$it', 'Rubric', 'm', 'ONE_PER_GRADE')")
            driver.sql("INSERT INTO criterion (id, rubric_id, name, weight, position) VALUES ('c-$it', '$it', 'C', 1.0, 0)")
        }
        listOf("s-m", "s-gone", "s-z", "s-a").forEach { driver.sql("INSERT INTO student (id, name) VALUES ('$it', 'Anna')") }
        driver.sql("INSERT INTO student (id, name) VALUES ('s-k', 'Ben')")
        listOf("k-m", "k-gone", "k-z", "k-a").forEach { driver.sql("INSERT INTO school_class (id, name) VALUES ('$it', '9b')") }
        driver.sql(
            "INSERT INTO class_student (class_id, student_id, position) " +
                "VALUES ('k-m', 's-a', 0), ('k-m', 's-m', 1), ('k-m', 's-z', 2), ('k-a', 's-k', 0)",
        )
        listOf("'e-m', 'r-m', 'k-m'", "'e-gone', 'r-m', 'k-m'", "'e-z', 'r-z', 'k-a'", "'e-a', 'r-m', 'k-m'").forEach {
            driver.sql("INSERT INTO evaluation (id, rubric_id, class_id, name) VALUES ($it, 'Term')")
        }
        listOf("e-m", "e-a").forEach {
            driver.sql(
                "INSERT INTO evaluation_student (evaluation_id, student_id, position) " +
                    "VALUES ('$it', 's-a', 0), ('$it', 's-m', 1), ('$it', 's-z', 2)",
            )
        }
        driver.sql("INSERT INTO evaluation_student (evaluation_id, student_id, position) VALUES ('e-z', 's-k', 0)")
        driver.sql("DELETE FROM evaluation WHERE id = 'e-gone'")
        driver.sql("DELETE FROM criterion WHERE id = 'c-r-gone'")
        driver.sql("DELETE FROM rubric WHERE id = 'r-gone'")
        driver.sql("DELETE FROM student WHERE id = 's-gone'")
        driver.sql("DELETE FROM school_class WHERE id = 'k-gone'")
    }

    private fun List<Map<String, String?>>.idsByParent(): List<Pair<String, List<String>>> =
        groupBy({ it.getValue("id")!! }, { it["student_id"] }).map { (parent, ids) -> parent to ids.filterNotNull() }

    private suspend fun SqlDriver.assertUpgraded(tables: List<String>, case: String) {
        assertEquals("13", value("PRAGMA user_version"), case)
        assertTrue(rows("PRAGMA foreign_key_check").isEmpty(), case)
        tables.forEach { table ->
            assertTrue(value("SELECT COUNT(*) FROM $table")!!.toInt() > 1, "$table $case")
            assertEquals("0", value("SELECT COUNT(*) FROM $table WHERE sort_key IS NOT rowid"), "$table $case")
        }
        listOf("grade_scale", "rubric").forEach { table ->
            assertEquals("0", value("SELECT COUNT(*) FROM $table WHERE source_share_id IS NOT NULL"), "$table $case")
        }
    }

    private companion object {
        val SORTED_TABLES = listOf("grade_scale", "grade", "rubric", "evaluation", "school_class", "student")
    }
}
