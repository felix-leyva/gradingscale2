package de.felixlf.gradingscale2.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.entities.daos.GradeMapper
import de.felixlf.gradingscale2.entities.daos.GradeScaleDao
import de.felixlf.gradingscale2.entities.daos.GradeScaleDaoImpl
import de.felixlf.gradingscale2.entities.daos.GradesDao
import de.felixlf.gradingscale2.entities.daos.GradesDaoImpl
import de.felixlf.gradingscale2.entities.daos.JoinGradeScaleMapper
import de.felixlf.gradingscale2.entities.daos.rubric.StudentSnapshotSql
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.testfixtures.ClassesDaos
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What orders the lists, which key a new row gets, and that an edit changes neither the key nor the source (#98). */
class SortKeyOrderTest {

    private class World(
        val driver: JdbcSqliteDriver,
        val database: Database,
        val daos: ClassesDaos,
        val scaleDao: GradeScaleDao,
        val gradesDao: GradesDao,
    )

    /** Three rows in every table, created in the order m, z, a: neither their alphabetical order nor its reverse. */
    private fun worldTest(block: suspend World.() -> Unit) = runBlocking {
        val driver = SqlClassesDaosFactory.inMemoryDriver()
        SqlClassesDaosFactory.create(driver).use { daos ->
            val queries = Database(driver).gradeScaleQueries
            val world = World(
                driver = driver,
                database = Database(driver),
                daos = daos,
                scaleDao = GradeScaleDaoImpl(queries, SqlTestDispatchers, JoinGradeScaleMapper { _, _, _ -> }),
                gradesDao = GradesDaoImpl(queries, SqlTestDispatchers, GradeMapper { _, _, _ -> }),
            )
            world.seed()
            world.block()
        }
    }

    private val students = CREATED.map { Student("s-$it", "Anna") }
    private val classes = CREATED.map { SchoolClass("k-$it", "9b", studentIds = students.map { student -> student.id }.toPersistentList()) }
    private val rubrics = CREATED.map {
        Rubric("r-$it", "Rubric", gradeScaleId = "gs-m", criteria = persistentListOf(Criterion("c-$it", "C", 1.0)))
    }
    private val evaluations = CREATED.map { Evaluation("e-$it", "r-m", "Term", classId = "k-m") }
    private val scales = listOf(
        GradeScale("gs-m", "Scale", 10.0, persistentListOf(grade("g-m", 0.9), grade("g-z", 0.5), grade("g-a", 0.5))),
        GradeScale("gs-z", "Scale", 10.0, persistentListOf()),
        GradeScale("gs-a", "Scale", 10.0, persistentListOf()),
    )

    private fun grade(uuid: String, percentage: Double, scaleId: String = "gs-m") = Grade(uuid, percentage, scaleId, "Scale", uuid)

    private suspend fun World.seed() {
        scales.forEach { assertTrue(scaleDao.upsertGradeScale(it).isSome()) }
        rubrics.forEach { assertTrue(daos.rubricDao.upsertRubric(it).isSome()) }
        assertTrue(daos.studentDao.upsertStudents(students).isSome())
        classes.forEach { assertTrue(daos.classDao.upsertClass(it).isSome()) }
        evaluations.forEach { assertTrue(daos.evaluationDao.upsertEvaluation(it).isSome()) }
    }

    /** Every list that has the stored order, by the last letter of its ids. */
    private suspend fun World.lists(): Map<String, List<String>> {
        val allScales = scaleDao.getGradeScales().first()
        val allEvaluations = daos.evaluationDao.getAllEvaluations().first()
        val byRubric = daos.evaluationDao.getEvaluationsByRubricId("r-m").first()
        val snapshot = StudentSnapshotSql(database.classesQueries).read(students.first())
        return mapOf(
            "scales" to allScales.map { it.id },
            "grades of all scales" to allScales.flatMap { scale -> scale.grades.map { it.uuid } },
            "grades of one scale" to assertNotNull(scaleDao.getGradeScaleById("gs-m").first()).grades.map { it.uuid },
            "grades by scale id" to gradesDao.getAllGradesFromGradeScale("gs-m").first().map { it.uuid },
            "rubrics" to daos.rubricDao.getRubrics().first().map { it.id },
            "classes" to daos.classDao.getAllClasses().first().map { it.id },
            "students" to daos.studentDao.getAllStudents().first().map { it.id },
            "evaluations" to allEvaluations.map { it.id },
            "roster in all evaluations" to allEvaluations.first().students.map { it.student.id },
            "evaluations by rubric" to byRubric.map { it.id },
            "roster in evaluations by rubric" to byRubric.first().students.map { it.student.id },
            "roster of one evaluation" to assertNotNull(daos.evaluationDao.getEvaluationById("e-m").first()).students.map { it.student.id },
            "classes of a deleted student" to snapshot.classIds,
            "evaluations of a deleted student" to snapshot.rosterEntries.map { it.evaluationId },
        ).mapValues { (_, ids) -> ids.map { it.substringAfterLast('-') } }
    }

    private suspend fun World.assertEveryList(order: List<String>) =
        lists().forEach { (list, ids) -> assertEquals(order, ids, list) }

    @Test
    fun lists_follow_the_key_and_then_the_id() = worldTest {
        assertEveryList(listOf("m", "z", "a"))

        SORTED_TABLES.forEach { driver.sql("UPDATE $it SET sort_key = 100 - rowid") }
        assertEveryList(listOf("a", "z", "m"))

        SORTED_TABLES.forEach { driver.sql("UPDATE $it SET sort_key = 5") }
        assertEveryList(listOf("a", "m", "z"))
    }

    @Test
    fun class_members_keep_their_position_whatever_the_keys_say() = worldTest {
        driver.sql("UPDATE student SET sort_key = 100 - rowid")

        assertEquals(List(3) { listOf("s-m", "s-z", "s-a") }, daos.classDao.getAllClasses().first().map { it.studentIds.toList() })
    }

    @Test
    fun a_batch_gets_increasing_keys_in_its_order() = worldTest {
        val pasted = List(30) { index -> Student("p${index * 17 % 30}", if (index == 4 || index == 21) "Max" else "Name $index") }
        val imported = GradeScale(
            id = "imported",
            gradeScaleName = "Imported",
            totalPoints = 10.0,
            grades = List(30) { grade("i${it * 17 % 30}", it / 30.0, "imported") }.toPersistentList(),
        )

        assertTrue(daos.classDao.upsertClass(SchoolClass("p", "P", studentIds = pasted.map { it.id }.toPersistentList()), pasted).isSome())
        assertTrue(scaleDao.upsertGradeScale(imported).isSome())

        assertEquals(students.map { it.id } + pasted.map { it.id }, idsByIncreasingKey("student", "id"))
        assertEquals(listOf("g-m", "g-z", "g-a") + imported.sortedGrades.map { it.uuid }, idsByIncreasingKey("grade", "uuid"))
    }

    private suspend fun World.idsByIncreasingKey(table: String, id: String): List<String?> {
        val rows = driver.rows("SELECT $id AS id, sort_key FROM $table ORDER BY sort_key")
        assertEquals(rows.size, rows.distinctBy { it["sort_key"] }.size, "every $table has its own key")
        return rows.map { it["id"] }
    }

    /** The six inserts on their own; without foreign keys, so that a row needs no parent. */
    private fun insertTest(block: suspend JdbcSqliteDriver.(table: String, insert: suspend (id: String) -> Unit) -> Unit) = runBlocking {
        SqlClassesDaosFactory.inMemoryDriver(foreignKeys = false).use { driver ->
            DatabaseSchemaInitializer(driver).initSchema()
            val database = Database(driver)
            val inserts = mapOf<String, suspend (String) -> Unit>(
                "grade_scale" to { id -> database.gradeScaleQueries.insertGradeScale(id, "Scale", 10.0) },
                "grade" to { id -> database.gradeScaleQueries.insertGrade(id, "A", 0.5, "gs") },
                "rubric" to { id -> database.rubricQueries.insertRubric(id, "Rubric", null, "gs", "CUSTOM", 0L) },
                "evaluation" to { id -> database.rubricQueries.insertEvaluation(id, "r", "Term", "k") },
                "school_class" to { id -> database.classesQueries.insertClass(id, "9b", 0L) },
                "student" to { id -> database.classesQueries.insertStudent(id, "Anna") },
            )
            assertEquals(SORTED_TABLES.toSet(), inserts.keys)
            inserts.forEach { (table, insert) -> driver.block(table, insert) }
        }
    }

    private suspend fun JdbcSqliteDriver.highestKey(table: String): Long = value("SELECT MAX(sort_key) FROM $table")!!.toLong()

    /** SQL cuts the time to whole milliseconds, which can be 1 ms early. */
    private suspend fun assertKeyIsNow(key: suspend () -> Long, table: String, write: suspend () -> Unit) {
        val before = System.currentTimeMillis()
        write()
        assertTrue(key() in before - 1..System.currentTimeMillis(), table)
    }

    @Test
    fun the_key_of_a_new_row_is_its_creation_time() = insertTest { table, insert ->
        assertKeyIsNow({ highestKey(table) }, "first row of $table") { insert("first") }

        sql("UPDATE $table SET sort_key = 1")
        assertKeyIsNow({ highestKey(table) }, "second row of $table") { insert("second") }
    }

    @Test
    fun after_a_clock_that_was_set_back_a_new_row_is_still_last() = insertTest { table, insert ->
        insert("first")
        insert("from the future")
        sql("UPDATE $table SET sort_key = 9000000000000 WHERE rowid = 2")

        insert("next")
        insert("last")

        assertEquals(listOf("9000000000000", "9000000000001", "9000000000002"), keys(table).drop(1))
    }

    private suspend fun JdbcSqliteDriver.keys(table: String): List<String?> =
        rows("SELECT sort_key FROM $table ORDER BY rowid").map { it["sort_key"] }

    @Test
    fun edits_keep_the_key_and_the_source() = worldTest {
        listOf("grade_scale", "rubric").forEach { driver.sql("UPDATE $it SET source_share_id = 'share-' || id") }
        val before = keysAndSources()

        val renamedGrades = scales.first().grades.map { if (it.uuid == "g-m") it.copy(namedGrade = "New") else it }.toPersistentList()
        assertTrue(scaleDao.upsertGradeScale(scales.first().copy(gradeScaleName = "New", grades = renamedGrades)).isSome())
        assertTrue(daos.rubricDao.upsertRubric(rubrics.first().copy(name = "New")).isSome())
        assertTrue(daos.classDao.upsertClass(classes.first().copy(name = "New", archived = true)).isSome())
        assertTrue(daos.studentDao.upsertStudents(listOf(students.first().copy(name = "New"))).isSome())
        assertTrue(daos.evaluationDao.upsertEvaluation(evaluations.first().copy(name = "New")).isSome())
        assertTrue(daos.evaluationDao.renameEvaluation("e-z", "New").isSome())

        assertEquals(before, keysAndSources())
        assertEveryList(listOf("m", "z", "a"))
        assertEquals("New", scaleDao.getGradeScaleById("gs-m").first()?.gradeScaleName)
        assertEquals("New", gradesDao.getGradeById("g-m").first()?.namedGrade)
        assertEquals("New", daos.rubricDao.getRubrics().first().first().name)
        assertEquals("New", daos.classDao.getAllClasses().first().first().name)
        assertEquals("New", daos.studentDao.getAllStudents().first().first().name)
        assertEquals(listOf("New", "New", "Term"), daos.evaluationDao.getAllEvaluations().first().map { it.name })
    }

    private suspend fun World.keysAndSources(): Map<String, List<Map<String, String?>>> =
        driver.dump().filterKeys { it in SORTED_TABLES }.mapValues { (_, rows) ->
            rows.map { row -> row.filterKeys { it in setOf("stored_rowid", "id", "uuid", "sort_key", "source_share_id") } }
        }

    /** With two equal percentages the place decides which grade is given, so an edit must not swap them. */
    @Test
    fun an_edited_grade_keeps_its_place_between_equal_percentages() = worldTest {
        val before = keysAndSources()

        assertEquals(Some(1L), gradesDao.upsertGrade(grade("g-z", 0.5).copy(namedGrade = "New")))

        assertEquals(before, keysAndSources())
        assertEquals("New", scaleDao.getGradeScaleById("gs-m").first()?.gradeByPercentageOrNull(0.6)?.namedGrade)
        assertEquals(Some(1L), gradesDao.upsertGrade(grade("g-m", 0.5)))
        assertEquals(before, keysAndSources())
        assertEquals("g-m", scaleDao.getGradeScaleById("gs-m").first()?.gradeByPercentageOrNull(0.6)?.namedGrade)
    }

    @Test
    fun a_grade_moved_to_another_scale_keeps_its_key() = worldTest {
        val before = keysAndSources()

        assertEquals(Some(1L), gradesDao.upsertGrade(grade("g-z", 0.5, "gs-a")))

        assertEquals(before, keysAndSources())
        assertEquals(listOf("g-m", "g-a"), gradesDao.getAllGradesFromGradeScale("gs-m").first().map { it.uuid })
        assertEquals(listOf("g-z"), gradesDao.getAllGradesFromGradeScale("gs-a").first().map { it.uuid })
    }

    /** The new grade has the highest percentage, and all rows are written again from the highest down. */
    @Test
    fun a_grade_added_to_a_scale_goes_last() = worldTest {
        val edited = scales.first().let { it.copy(grades = (listOf(grade("g-0", 1.0)) + it.grades).toPersistentList()) }

        assertTrue(scaleDao.upsertGradeScale(edited).isSome())
        assertEquals(Some(1L), gradesDao.upsertGrade(grade("g-1", 0.7)))

        val stored = assertNotNull(scaleDao.getGradeScaleById("gs-m").first())
        assertEquals(listOf("g-m", "g-z", "g-a", "g-0", "g-1"), stored.grades.map { it.uuid })
        assertEquals(listOf("g-0", "g-m", "g-1", "g-z", "g-a"), stored.sortedGrades.map { it.uuid })
    }

    @Test
    fun a_grade_of_an_unknown_scale_is_refused_and_nothing_changes() = worldTest {
        val before = driver.dump()

        assertEquals(None, gradesDao.upsertGrade(grade("g-new", 0.3, "gs-gone")))
        assertEquals(None, gradesDao.upsertGrade(grade("g-z", 0.3, "gs-gone")))

        assertEquals(before, driver.dump())
    }

    private companion object {
        val CREATED = listOf("m", "z", "a")
        val SORTED_TABLES = listOf("grade_scale", "grade", "rubric", "evaluation", "school_class", "student")
    }
}
