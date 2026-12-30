package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.storedScales
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.ReleasedGradeScales.oldUuid
import de.felixlf.gradingscale2.entities.daos.GradeScaleDao
import de.felixlf.gradingscale2.entities.daos.GradeScaleDaoImpl
import de.felixlf.gradingscale2.entities.daos.JoinGradeScaleMapper
import de.felixlf.gradingscale2.entities.daos.WeightedGradeDao
import de.felixlf.gradingscale2.entities.daos.weightedgrade.DbToWeightedGradeMapperImpl
import de.felixlf.gradingscale2.entities.daos.weightedgrade.WeightedGradeDaoImpl
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.rubric.Criterion
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.CustomLevel
import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.LevelMode
import de.felixlf.gradingscale2.entities.models.rubric.RosterStudent
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.store.LegacyClassesFixture
import de.felixlf.gradingscale2.testfixtures.ClassesDaos
import de.felixlf.gradingscale2.testfixtures.RecordingDamagedDataReporter
import de.felixlf.gradingscale2.webmigration.LegacyMigrationError
import de.felixlf.gradingscale2.webmigration.LegacyMigrationOutcome
import de.felixlf.gradingscale2.webmigration.LegacyStore
import de.felixlf.gradingscale2.webmigration.LegacyWebFixtures
import de.felixlf.gradingscale2.webmigration.LegacyWebMigration
import de.felixlf.gradingscale2.webmigration.LegacyWebReader
import de.felixlf.gradingscale2.webmigration.LegacyWebText
import de.felixlf.gradingscale2.webmigration.LegacyWebWriter
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** The copy into real SQLite (foreign keys on), read back through the SQL DAOs. */
class LegacyWebMigrationTest {

    private class Harness(
        val driver: FailingDriver,
        val daos: ClassesDaos,
        val scaleDao: GradeScaleDao,
        val weightedDao: WeightedGradeDao,
        val migration: LegacyWebMigration,
    ) {
        suspend fun migrate(text: LegacyWebText) = migration.migrate { text }
    }

    private fun migrationTest(block: suspend Harness.() -> Unit) = runBlocking {
        val jdbc = SqlClassesDaosFactory.inMemoryDriver()
        SqlClassesDaosFactory.create(jdbc).use { daos ->
            val driver = FailingDriver(jdbc)
            val database = Database(driver)
            val reader = LegacyWebReader(RecordingDamagedDataReporter())
            Harness(
                driver = driver,
                daos = daos,
                scaleDao = GradeScaleDaoImpl(database.gradeScaleQueries, SqlTestDispatchers, JoinGradeScaleMapper { _, _, _ -> }),
                weightedDao = WeightedGradeDaoImpl(DbToWeightedGradeMapperImpl(), database.weightedGradeQueries, SqlTestDispatchers),
                migration = LegacyWebMigration(driver, database, reader, LegacyWebWriter(database)),
            ).block()
        }
    }

    private val zoe = Student("s-z", "Zoe")
    private val ana = Student("s-a", "Ana")
    private val mia = Student("s-m", "Mia")

    private val oral = Rubric(
        id = "r-z",
        name = "Oral",
        subject = "Spanish",
        gradeScaleId = "9",
        levelMode = LevelMode.Custom(persistentListOf(CustomLevel("lv-z", "Good", 0.6), CustomLevel("lv-a", "Basic", 0.0))),
        criteria = persistentListOf(
            Criterion("c-z", "Content", 0.6, persistentListOf(Criterion("c-z2", "Facts", 0.75), Criterion("c-z1", "Order", 0.25))),
            Criterion("c-a", "Style", 0.4),
        ),
        descriptors = persistentListOf(
            Descriptor("r-z", "c-a", "lv-a", "Plain"),
            Descriptor("r-z", "c-z2", "lv-z", "All facts right"),
        ),
    )

    private val talk = Rubric(
        id = "r-a",
        name = "Talk",
        gradeScaleId = "gone",
        criteria = persistentListOf(Criterion("c-only", "Delivery", 1.0)),
        isDraft = true,
        deletedScaleLevels = persistentListOf(CustomLevel("g-gone2", "2", 0.5), CustomLevel("g-gone1", "6", 0.0)),
    )

    private val releasedGrades = listOf(
        CriterionGrade("e-a", "s-a", "c-only", "g-gone2", 0.5),
        CriterionGrade("e-z", "s-a", "c-a", "lv-z", 1.0),
        CriterionGrade("e-z", "s-m", "c-a", "lv-a", 0.0),
        CriterionGrade("e-z", "s-z", "c-z2", "lv-z", null),
    )

    private suspend fun Harness.assertHoldsTheReleasedData() {
        val nine = GradeScale(
            "9",
            "Nine",
            20.0,
            persistentListOf(Grade("B", 0.5, "9", "Nine", "g-z"), Grade("A", 0.9, "9", "Nine", "g-a")),
        )
        val zero = GradeScale("0", "Zero", 10.0, persistentListOf())
        val three = GradeScale("3", "Three", 15.0, persistentListOf(Grade("1", 0.88, "3", "Three", "g-m")))
        assertEquals(listOf(nine, zero, three), scaleDao.getGradeScales().first())
        assertEquals(
            listOf(WeightedGrade(0.8, 2.0, "w-z"), WeightedGrade(0.25, 1.0, "w-a"), WeightedGrade(1.0, 0.0, "w-m")),
            weightedDao.getAllWeightedGrades().first(),
        )
        assertEquals(listOf(oral, talk), daos.rubricDao.getRubrics().first())
        assertEquals(listOf(zoe, ana, mia), daos.studentDao.getAllStudents().first())
        assertEquals(
            listOf(
                SchoolClass("k-z", "9b", studentIds = persistentListOf("s-a", "s-z")),
                SchoolClass("k-a", "Old", archived = true, studentIds = persistentListOf("s-m")),
            ),
            daos.classDao.getAllClasses().first(),
        )
        val termTwo = persistentListOf(RosterStudent(zoe), RosterStudent(ana), RosterStudent(mia, leftClass = true))
        val termOne = persistentListOf(RosterStudent(zoe), RosterStudent(ana))
        assertEquals(
            listOf(
                Evaluation("e-z", "r-z", "Term 2", "k-z", "9b", termTwo),
                Evaluation("e-a", "r-a", "Term 1", "k-z", "9b", termOne),
            ),
            daos.evaluationDao.getAllEvaluations().first(),
        )
        assertEquals(
            listOf("s-z", "s-m", "s-a"),
            driver.strings("SELECT student_id FROM evaluation_student WHERE evaluation_id = 'e-z' ORDER BY position"),
        )
        assertEquals(releasedGrades, daos.gradeDao.getGradesForEvaluations(listOf("e-z", "e-a")).first())
        assertEquals(0, daos.foreignKeyViolations())
    }

    private suspend fun SqlDriver.strings(sql: String): List<String?> = executeQuery(
        identifier = null,
        sql = sql,
        // The JDBC driver is synchronous, so cursor.next() is always an immediate QueryResult.Value.
        mapper = { cursor ->
            val rows = generateSequence { if (cursor.next().value) cursor else null }
            QueryResult.Value(rows.map { it.getString(0) }.toList())
        },
        parameters = 0,
    ).await()

    private suspend fun Harness.rowCounts(): Map<String, String?> = listOf(
        "grade_scale",
        "grade",
        "weighted_grade",
        "rubric",
        "criterion",
        "custom_level",
        "descriptor",
        "evaluation",
        "evaluation_student",
        "criterion_grade",
        "school_class",
        "student",
        "class_student",
    ).associateWith { driver.strings("SELECT COUNT(*) FROM $it").single() }

    private suspend fun Harness.isEmpty(): Boolean = rowCounts().values.all { it == "0" }

    private suspend fun Harness.hasMarker(): Boolean =
        driver.strings("SELECT name FROM sqlite_master WHERE name = 'web_storage_migration'").isNotEmpty()

    @Test
    fun every_item_arrives_and_reads_back_equal() = migrationTest {
        assertEquals(LegacyMigrationOutcome.Copied(0).right(), migrate(LegacyWebFixtures.released))

        assertHoldsTheReleasedData()
    }

    @Test
    fun pre_classes_data_arrives_with_the_ids_of_the_sql_migration() = migrationTest {
        assertEquals(LegacyMigrationOutcome.Copied(1).right(), migrate(LegacyWebText(null, null, LegacyWebFixtures.preClassesRubrics)))

        assertEquals(LegacyClassesFixture.expectedClasses, daos.classDao.getAllClasses().first())
        assertEquals(LegacyClassesFixture.expectedStudents, daos.studentDao.getAllStudents().first())
        val evaluations = daos.evaluationDao.getAllEvaluations().first()
        assertEquals(LegacyClassesFixture.expectedClassIdByEvaluation, evaluations.associate { it.id to it.classId })
        LegacyClassesFixture.expectedRosters.forEach { (id, roster) ->
            val stored = driver.strings("SELECT student_id FROM evaluation_student WHERE evaluation_id = '$id' ORDER BY position")
            assertEquals(roster, stored, "evaluation=$id")
        }
        assertEquals(
            LegacyClassesFixture.expectedGrades,
            daos.gradeDao.getGradesForEvaluations(evaluations.map { it.id }).first(),
        )
        assertEquals(0, daos.foreignKeyViolations())
    }

    @Test
    fun a_second_run_reads_nothing_and_changes_nothing() = migrationTest {
        migrate(LegacyWebFixtures.released)
        assertTrue(daos.studentDao.upsertStudents(listOf(ana.copy(name = "Ana B."))).isSome())

        val second = migration.migrate { fail("the stored data must not be read again") }

        assertEquals(LegacyMigrationOutcome.AlreadyDone.right(), second)
        assertEquals("Ana B.", daos.studentDao.getStudentById("s-a").first()?.name)
        assertEquals("3", rowCounts()["student"])
    }

    @Test
    fun a_failure_halfway_leaves_nothing_behind_and_the_next_start_copies_everything() = migrationTest {
        driver.failOn = "criterion_grade"

        val failed = migrate(LegacyWebFixtures.released)

        assertEquals(LegacyMigrationError.WriteFailed("IllegalStateException").left(), failed)
        assertFalse("Ana" in failed.toString())
        assertTrue(isEmpty(), "counts=${rowCounts()}")
        assertFalse(hasMarker())

        driver.failOn = null
        assertEquals(LegacyMigrationOutcome.Copied(0).right(), migrate(LegacyWebFixtures.released))
        assertHoldsTheReleasedData()
    }

    @Test
    fun a_failing_marker_takes_the_rows_with_it() = migrationTest {
        driver.failOn = "INSERT INTO web_storage_migration"

        assertEquals(LegacyMigrationError.WriteFailed("IllegalStateException").left(), migrate(LegacyWebFixtures.released))

        assertTrue(isEmpty(), "counts=${rowCounts()}")
        assertFalse(hasMarker())
    }

    @Test
    fun stored_data_that_cannot_be_read_from_the_browser_fails_the_copy() = migrationTest {
        val failed = migration.migrate { throw IllegalStateException("SecurityError") }

        assertEquals(LegacyMigrationError.WriteFailed("IllegalStateException").left(), failed)
        assertFalse(hasMarker())
    }

    @Test
    fun a_database_that_cannot_be_opened_is_reported_without_reading_the_stored_data() = migrationTest {
        driver.close()
        val closed = SqlClassesDaosFactory.inMemoryDriver()
        val broken = object : SqlDriver by closed {
            override fun <R> executeQuery(
                identifier: Int?,
                sql: String,
                mapper: (SqlCursor) -> QueryResult<R>,
                parameters: Int,
                binders: (SqlPreparedStatement.() -> Unit)?,
            ): QueryResult<R> = error("cannot open")
        }
        val database = Database(broken)
        val sut = LegacyWebMigration(broken, database, LegacyWebReader(RecordingDamagedDataReporter()), LegacyWebWriter(database))

        val failed = sut.migrate { fail("nothing to copy into") }

        assertEquals(LegacyMigrationError.OpenFailed("IllegalStateException").left(), failed)
        closed.close()
    }

    @Test
    fun a_new_user_gets_the_marker_and_no_rows() = migrationTest {
        listOf(
            LegacyWebText(null, null, null),
            LegacyWebText("", "", ""),
            LegacyWebText("""{"gradeScales":[]}""", """{"weightedGrades":[]}""", "{}"),
        ).forEach { text ->
            driver.execute(null, "DROP TABLE IF EXISTS web_storage_migration", 0).await()

            assertEquals(LegacyMigrationOutcome.Copied(0).right(), migrate(text), "text=$text")
            assertTrue(isEmpty())
            assertTrue(hasMarker())
        }
    }

    /** An empty list was written by a teacher who deleted every scale; no document at all means a new user. */
    @Test
    fun only_a_stored_scale_document_stops_the_built_in_scales() {
        listOf(
            null to false,
            "" to false,
            """{"gradeScales":[]}""" to true,
            LegacyWebFixtures.gradeScales to true,
        ).forEach { (scales, isCreated) ->
            migrationTest {
                assertTrue(migrate(LegacyWebText(scales, null, LegacyWebFixtures.rubrics)).isRight())

                assertEquals(isCreated, scaleDao.areBuiltInGradeScalesCreated().getOrNull(), "scales=$scales")
            }
        }
    }

    private fun scaleDocument(scales: List<StoredScale>): String =
        scales.joinToString(",", """{"gradeScales":[""", "]}") { scale ->
            val grades = scale.grades.joinToString(",") {
                """{"namedGrade":"${it.name}","percentage":${it.percentage},""" +
                    """"idOfGradeScale":"${scale.id}","nameOfScale":"","uuid":"${it.uuid}"}"""
            }
            """{"id":"${scale.id}","gradeScaleName":"${scale.name}","totalPoints":10.0,"grades":[$grades]}"""
        }

    /** What the web app stored for a teacher with the built-in scales; "3" was deleted. */
    private val builtInText = LegacyWebText(
        gradeScales = scaleDocument(ReleasedGradeScales.old.filterNot { it.id == "3" }),
        weightedGrades = null,
        rubrics = """{"schemaVersion":2,"rubrics":[
            {"id":"r1","name":"R","gradeScaleId":"0","criteria":[{"id":"c1","name":"C","weight":1.0}],
              "descriptors":[{"rubricId":"r1","criterionId":"c1","levelKey":"${oldUuid(0, 2)}","text":"T"}]},
            {"id":"r3","name":"R3","gradeScaleId":"3","criteria":[{"id":"c3","name":"C","weight":1.0}],
              "deletedScaleLevels":[{"id":"${oldUuid(3, 0)}","name":"1","startPercent":0.0}]}],
          "students":[{"id":"s1","name":"Ana"}],"classes":[{"id":"k1","name":"9b","studentIds":["s1"]}],
          "evaluations":[{"id":"e1","rubricId":"r1","name":"E","classId":"k1","roster":[{"studentId":"s1"}]}],
          "criterionGrades":[{"evaluationId":"e1","studentId":"s1","criterionId":"c1","levelKey":"${oldUuid(0, 5)}"}]}""",
    )

    private suspend fun Harness.assertHoldsTheFixedIds() {
        assertEquals(
            ReleasedGradeScales.withFixedIds.filterNot { it.id == "builtin-3" },
            driver.storedScales(),
        )
        val (mapped, deleted) = daos.rubricDao.getRubrics().first()
        assertEquals("builtin-0", mapped.gradeScaleId)
        assertEquals(listOf(Descriptor("r1", "c1", "builtin-0-2", "T")), mapped.descriptors)
        assertEquals("3", deleted.gradeScaleId)
        assertEquals(listOf(oldUuid(3, 0)), deleted.deletedScaleLevels.map { it.id })
        assertEquals(listOf("builtin-0-5"), daos.gradeDao.getGradesForEvaluation("e1").first().map { it.levelKey })
        assertEquals(0, daos.foreignKeyViolations())
    }

    /** On a database of the current schema version, where no migration runs by itself: a later one must not break this. */
    @Test
    fun built_in_scales_get_their_fixed_ids_in_the_copy() = migrationTest {
        assertEquals(LegacyMigrationOutcome.Copied(0).right(), migrate(builtInText))

        assertHoldsTheFixedIds()
        assertTrue(driver.strings("SELECT name FROM sqlite_master WHERE name LIKE 'migration_%'").isEmpty())
    }

    /** The rows, their sort keys and the second run of 6.sqm go through the capture triggers (#107). */
    @Test
    fun the_copy_records_no_change_for_sync() = migrationTest {
        assertEquals(LegacyMigrationOutcome.Copied(0).right(), migrate(builtInText))

        assertTrue(driver.value("SELECT COUNT(*) FROM grade")!!.toInt() > 0)
        assertEquals("0", driver.value("SELECT COUNT(*) FROM syncable"))
        assertEquals("0", driver.value("SELECT capture FROM sync_state"))
    }

    @Test
    fun a_failure_in_the_id_mapping_takes_the_rows_and_the_marker_with_it() = migrationTest {
        driver.failOn = "UPDATE criterion_grade SET level_key"

        assertEquals(LegacyMigrationError.WriteFailed("IllegalStateException").left(), migrate(builtInText))
        assertTrue(isEmpty(), "counts=${rowCounts()}")
        assertFalse(hasMarker())
        assertEquals(false, scaleDao.areBuiltInGradeScalesCreated().getOrNull())

        driver.failOn = null
        assertEquals(LegacyMigrationOutcome.Copied(0).right(), migrate(builtInText))
        assertHoldsTheFixedIds()
    }

    /** In "own" the document order, the uuids and the percentages each give another order, and two percentages are equal. */
    private val ownScales = listOf(
        StoredScale(
            id = "own",
            name = "Own",
            grades = listOf(
                StoredGrade("g-m", "Middle", 0.5),
                StoredGrade("g-z", "Low", 0.2),
                StoredGrade("g-a", "Also middle", 0.5),
                StoredGrade("g-k", "High", 0.9),
            ),
        ),
        StoredScale("fine", "Fine", listOf(StoredGrade("g-b", "Pass", 0.4))),
    )
    private val ownText = LegacyWebFixtures.released.copy(gradeScales = scaleDocument(ownScales))

    private suspend fun Harness.assertHoldsTheOwnScalesInDocumentOrder() {
        val copied = scaleDao.getGradeScales().first()
        assertEquals(ownScales.map { it.id }, copied.map { it.id })
        assertEquals(ownScales.map { scale -> scale.grades.map { it.uuid } }, copied.map { scale -> scale.grades.map { it.uuid } })
        assertEquals(copied.first(), scaleDao.getGradeScaleById("own").first())
        SORTED_TABLES.forEach { table ->
            val keys = driver.rows("SELECT rowid AS stored_rowid, sort_key FROM $table ORDER BY rowid")
            assertTrue(keys.isNotEmpty(), table)
            assertEquals(keys.map { it["stored_rowid"] }, keys.map { it["sort_key"] }, table)
        }
    }

    @Test
    fun the_order_of_the_documents_is_stored_as_the_schema_migration_stores_it() = migrationTest {
        assertEquals(LegacyMigrationOutcome.Copied(0).right(), migrate(ownText))

        assertHoldsTheOwnScalesInDocumentOrder()
    }

    @Test
    fun a_failure_in_the_stored_order_takes_the_rows_and_the_marker_with_it() = migrationTest {
        SORTED_TABLES.forEach { table ->
            driver.failOn = "UPDATE $table SET sort_key"

            assertEquals(LegacyMigrationError.WriteFailed("IllegalStateException").left(), migrate(ownText), table)
            assertTrue(isEmpty(), "table=$table counts=${rowCounts()}")
            assertFalse(hasMarker(), table)
        }
        driver.failOn = null
        assertEquals(LegacyMigrationOutcome.Copied(0).right(), migrate(ownText))
        assertHoldsTheOwnScalesInDocumentOrder()
    }

    @Test
    fun items_created_after_the_copy_are_last() = migrationTest {
        migrate(LegacyWebFixtures.released)
        val scale = GradeScale("1", "New", 10.0, persistentListOf(Grade("A", 0.9, "1", "New", "g-0")))

        assertTrue(scaleDao.upsertGradeScale(scale).isSome())
        assertTrue(daos.rubricDao.upsertRubric(talk.copy(id = "r-0", criteria = persistentListOf(Criterion("c-0", "C", 1.0)))).isSome())
        assertTrue(daos.seedEvaluation("e-0", "r-0", "New", Student("s-0", "New")).isSome())

        assertEquals(listOf("9", "0", "3", "1"), scaleDao.getGradeScales().first().map { it.id })
        assertEquals(listOf("r-z", "r-a", "r-0"), daos.rubricDao.getRubrics().first().map { it.id })
        assertEquals(listOf("k-z", "k-a", "class-e-0"), daos.classDao.getAllClasses().first().map { it.id })
        assertEquals(listOf("s-z", "s-a", "s-m", "s-0"), daos.studentDao.getAllStudents().first().map { it.id })
        assertEquals(listOf("e-z", "e-a", "e-0"), daos.evaluationDao.getAllEvaluations().first().map { it.id })
    }

    /** An install of the versions up to 2.0.1, so that the first sync finds no differences between it and an old web profile. */
    @Test
    fun untouched_built_in_scales_equal_those_of_a_new_install() = migrationTest {
        assertTrue(migrate(LegacyWebText(scaleDocument(ReleasedGradeScales.old), null, null)).isRight())

        val copied = driver.dump()
        val fresh = SqlClassesDaosFactory.inMemoryDriver().use { jdbc ->
            DatabaseSchemaInitializer(jdbc).initSchema()
            val scales = ReleasedGradeScales.withFixedIds.map { scale ->
                val grades = scale.grades.map { Grade(it.name, it.percentage, scale.id, scale.name, it.uuid) }.toPersistentList()
                GradeScale(scale.id, scale.name, scale.totalPoints, grades)
            }.toImmutableList()
            val dao = GradeScaleDaoImpl(Database(jdbc).gradeScaleQueries, SqlTestDispatchers, JoinGradeScaleMapper { _, _, _ -> })
            assertTrue(dao.createBuiltInGradeScales(scales).isSome())
            jdbc.dump()
        }
        listOf("grade_scale", "grade", "built_in_scales_created").forEach { assertEquals(fresh[it], copied[it], it) }
    }

    /** A web database of #96 whose first copy failed: schema 5, empty, no marker. */
    @Test
    fun an_upgraded_database_without_a_finished_copy_is_filled_or_stays_seedable() = runBlocking {
        listOf(builtInText to true, LegacyWebText(null, null, null) to false).forEach { (text, isCreated) ->
            OldDatabase.create(version = 5).use { driver ->
                DatabaseSchemaInitializer(driver).initSchema()
                val database = Database(driver)
                val sut = LegacyWebMigration(driver, database, LegacyWebReader(RecordingDamagedDataReporter()), LegacyWebWriter(database))

                assertEquals(LegacyMigrationOutcome.Copied(0).right(), sut.migrate { text })

                assertEquals(if (isCreated) 9 else 0, driver.storedScales().size)
                assertEquals(if (isCreated) "1" else "0", driver.value("SELECT COUNT(*) FROM built_in_scales_created"))
            }
        }
    }

    /** The flag is already set when other data stood in the database, and setting it again must not fail the copy. */
    @Test
    fun a_flag_that_is_already_set_does_not_stop_the_copy() = migrationTest {
        driver.execute(null, "INSERT INTO built_in_scales_created (only_row) VALUES (1)", 0).await()

        assertEquals(LegacyMigrationOutcome.Copied(0).right(), migrate(builtInText))
        assertHoldsTheFixedIds()
    }

    @Test
    fun an_unreadable_document_writes_nothing_and_no_marker() = migrationTest {
        val failed = migrate(LegacyWebFixtures.released.copy(weightedGrades = """{"weightedGrades":["""))

        assertEquals(LegacyMigrationError.UnreadableStore(LegacyStore.WEIGHTED_GRADES).left(), failed)
        assertTrue(isEmpty())
        assertFalse(hasMarker())
    }

    @Test
    fun damaged_rubrics_and_scales_stay_as_hidden_rows_with_their_evaluations_and_grades() = migrationTest {
        val rubrics = """{"rubrics":[
            {"id":"r-half","name":"Half","gradeScaleId":"no-points","criteria":[{"id":"c-half","name":"C","weight":0.5}]},
            {"id":"r-mode","name":"Later","gradeScaleId":"s-ok","levelMode":{"type":"LaterMode"},"criteria":[{"id":"c-mode","name":"C","weight":1.0}]},
            {"id":"r-ok","name":"Ok","gradeScaleId":"s-ok","criteria":[{"id":"c-ok","name":"C","weight":1.0}]}],
          "students":[{"id":"s1","name":"Ana"}],"classes":[{"id":"k1","name":"9b","studentIds":["s1"]}],
          "evaluations":[{"id":"e1","rubricId":"r-half","name":"E","classId":"k1","roster":[{"studentId":"s1"}]},
            {"id":"e2","rubricId":"r-mode","name":"E","classId":"k1","roster":[{"studentId":"s1"}]}],
          "criterionGrades":[{"evaluationId":"e1","studentId":"s1","criterionId":"c-half","levelKey":"l"},
            {"evaluationId":"e2","studentId":"s1","criterionId":"c-mode","levelKey":"l"}]}"""
        val scales = """{"gradeScales":[{"id":"no-points","gradeScaleName":"Zero points","totalPoints":0.0,"grades":[]},
            {"id":"s-ok","gradeScaleName":"Ok","totalPoints":10.0,"grades":[]}]}"""

        assertEquals(LegacyMigrationOutcome.Copied(0).right(), migrate(LegacyWebText(scales, null, rubrics)))

        assertEquals(listOf("r-ok"), daos.rubricDao.getRubrics().first().map { it.id })
        assertEquals(listOf("r-half", "r-mode", "r-ok"), driver.strings("SELECT id FROM rubric ORDER BY rowid"))
        assertEquals("LaterMode", driver.strings("SELECT level_mode_type FROM rubric WHERE id = 'r-mode'").single())
        assertEquals(listOf("s-ok"), scaleDao.getGradeScales().first().map { it.id })
        assertEquals<Set<String>?>(setOf("no-points", "s-ok"), scaleDao.getStoredGradeScaleIds().getOrNull())
        assertEquals(listOf("e1", "e2"), daos.evaluationDao.getAllEvaluations().first().map { it.id })
        assertEquals(listOf("e1", "e2"), daos.gradeDao.getGradesForEvaluations(listOf("e1", "e2")).first().map { it.evaluationId })
        assertEquals(0, daos.foreignKeyViolations())
    }

    /** A damaged grade must not turn into NULL, which is a valid grade: "the level's own percent". */
    @Test
    fun damaged_criterion_grades_arrive_damaged() = migrationTest {
        val stored = listOf("1.5", "-0.5", "Infinity", "-Infinity", "NaN", "null")
        val criteria = stored.indices.joinToString(",") { """{"id":"c$it","name":"C","weight":${1.0 / stored.size}}""" }
        val grades = stored.withIndex().joinToString(",") { (index, exact) ->
            """{"evaluationId":"e1","studentId":"s1","criterionId":"c$index","levelKey":"l","exactPercent":$exact}"""
        }
        val rubrics = """{"rubrics":[{"id":"r1","name":"R","gradeScaleId":"gs","criteria":[$criteria]}],
          "students":[{"id":"s1","name":"Ana"}],"classes":[{"id":"k1","name":"9b","studentIds":["s1"]}],
          "evaluations":[{"id":"e1","rubricId":"r1","name":"E","classId":"k1","roster":[{"studentId":"s1"}]}],
          "criterionGrades":[$grades]}"""

        assertEquals(LegacyMigrationOutcome.Copied(0).right(), migrate(LegacyWebText(null, null, rubrics)))

        val copied = daos.gradeDao.getGradesForEvaluation("e1").first()
        assertEquals(
            listOf(1.5, -0.5, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, -1.0, null),
            copied.map { it.exactPercent },
        )
        assertEquals(List(5) { true } + false, copied.map { it.isDamaged })
        assertEquals(listOf("1"), driver.strings("SELECT damaged_items FROM web_storage_migration"))
    }

    @Test
    fun duplicates_do_not_abort_the_copy() = migrationTest {
        val rubrics = """{"rubrics":[{"id":"r1","name":"R","gradeScaleId":"gs","criteria":[{"id":"c1","name":"C","weight":1.0}]}],
          "classes":[{"id":"k0","name":"Twice","studentIds":["s0","s0"]}],"students":[{"id":"s0","name":"Ben"}],
          "evaluations":[{"id":"e1","rubricId":"r1","name":"E","groupName":"9b",
            "students":[{"id":"s1","name":"Anna"},{"id":"s1","name":"Anna"}]}],
          "criterionGrades":[{"evaluationId":"e1","studentId":"s1","criterionId":"c1","levelKey":"first"},
            {"evaluationId":"e1","studentId":"s1","criterionId":"c1","levelKey":"second"}]}"""

        val result = migrate(LegacyWebText(null, null, rubrics))

        assertTrue(result.isRight(), "result=$result")
        assertEquals(listOf("first"), daos.gradeDao.getGradesForEvaluation("e1").first().map { it.levelKey })
        assertEquals(listOf("s0"), daos.classDao.getAllClasses().first().first().studentIds.toList())
        assertEquals(0, daos.foreignKeyViolations())
    }

    @Test
    fun parent_ids_come_from_the_containing_item() = migrationTest {
        val scales = """{"gradeScales":[{"id":"gs","gradeScaleName":"S","totalPoints":10.0,
            "grades":[{"namedGrade":"A","percentage":0.9,"idOfGradeScale":"","nameOfScale":"","uuid":"g1"},
              {"namedGrade":"B","percentage":0.1,"idOfGradeScale":"elsewhere","nameOfScale":"old","uuid":"g2"}]}]}"""
        val rubrics = """{"rubrics":[{"id":"r1","name":"R","gradeScaleId":"gs",
            "levelMode":{"type":"de.felixlf.gradingscale2.entities.models.rubric.LevelMode.OnePerGrade"},
            "criteria":[{"id":"c1","name":"C","weight":1.0}],
            "descriptors":[{"rubricId":"wrong","criterionId":"c1","levelKey":"g1","text":"T"}]},
          {"id":"r2","name":"R2","gradeScaleId":"gs",
            "levelMode":{"type":"de.felixlf.gradingscale2.entities.models.rubric.LevelMode.Custom","levels":[{"id":"l","name":"L","startPercent":0.0}]},
            "criteria":[{"id":"c2","name":"C","weight":1.0}]}]}"""

        migrate(LegacyWebText(scales, null, rubrics))

        assertEquals(
            listOf(Grade("A", 0.9, "gs", "S", "g1"), Grade("B", 0.1, "gs", "S", "g2")),
            scaleDao.getGradeScales().first().single().grades,
        )
        assertEquals(listOf("ONE_PER_GRADE", "CUSTOM"), driver.strings("SELECT level_mode_type FROM rubric ORDER BY rowid"))
        assertEquals(listOf(Descriptor("r1", "c1", "g1", "T")), daos.rubricDao.getDescriptorsForRubric("r1").first())
    }

    @Test
    fun the_marker_holds_what_was_left_out_and_the_prints_of_the_copied_texts() = migrationTest {
        val scales = """{"gradeScales":[{"id":"bad"},{"id":"zero","gradeScaleName":"Z","totalPoints":0.0,"grades":[]}]}"""

        migrate(LegacyWebText(scales, weightedGrades = null, rubrics = ""))

        fun marker(column: String) = "SELECT $column FROM web_storage_migration"
        assertEquals(listOf("1"), driver.strings(marker("skipped_items")))
        assertEquals(listOf("1"), driver.strings(marker("damaged_items")))
        assertEquals(listOf("${scales.length}:${fnv1a(scales)}"), driver.strings(marker("grade_scales_print")))
        assertNull(driver.strings(marker("weighted_grades_print")).single())
        assertEquals(listOf("0:cbf29ce484222325"), driver.strings(marker("rubrics_print")))
    }

    /** Computed here with the JDK's arithmetic, so that the print stays comparable with what a later cleanup computes. */
    private fun fnv1a(text: String): String {
        val prime = java.math.BigInteger("100000001b3", 16)
        val modulus = java.math.BigInteger.ONE.shiftLeft(64)
        return text.fold(java.math.BigInteger("cbf29ce484222325", 16)) { hash, character ->
            hash.xor(java.math.BigInteger.valueOf(character.code.toLong())).multiply(prime).mod(modulus)
        }.toString(16)
    }

    @Test
    fun a_skipped_scale_keeps_its_id_so_that_it_is_not_generated_again() = migrationTest {
        val scales = """{"gradeScales":[{"id":"0","gradeScaleName":"Mine","totalPoints":"NaN","grades":[]}]}"""
        val rubrics = """{"rubrics":[{"id":"r1","name":"R","gradeScaleId":"0","criteria":[{"id":"c1","name":"C","weight":1.0}]}]}"""

        assertEquals(LegacyMigrationOutcome.Copied(1).right(), migrate(LegacyWebText(scales, null, rubrics)))

        assertTrue(scaleDao.getGradeScales().first().isEmpty())
        assertEquals<Set<String>?>(setOf("0"), scaleDao.getStoredGradeScaleIds().getOrNull())
        assertEquals("0", daos.rubricDao.getRubrics().first().single().gradeScaleId)
    }

    private companion object {
        val SORTED_TABLES = listOf("grade_scale", "grade", "rubric", "evaluation", "school_class", "student")
    }
}
