package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import arrow.core.getOrElse
import arrow.core.right
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.RowKeyCodec
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.store.LegacyClassesFixture
import de.felixlf.gradingscale2.testfixtures.ClassesDaos
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 4.sqm against the canonical legacy fixture, held to the same expectation as RubricStoreMigrationTest. Android runs
 * migrations in onUpgrade before enabling foreign keys, JVM and iOS with them on, so both modes are checked.
 */
class ClassesMigrationSqlTest {

    private val classesTables = listOf(
        "rubric", "criterion", "custom_level", "descriptor", "evaluation", "evaluation_student", "criterion_grade",
        "school_class", "student", "class_student",
    )

    @Test
    fun sql_migration_canonical_fixture() = runBlocking {
        SqlClassesDaosFactory.inMemoryDriver(foreignKeys = true).use { driver ->
            createLegacyDatabase(driver)
            driver.execute(null, "PRAGMA user_version = 4", 0).await()

            DatabaseSchemaInitializer(driver).initSchema()

            assertEquals(5L, driver.queryLong("PRAGMA user_version"))
            assertTrue(driver.queryRows("PRAGMA foreign_key_check", columns = 4).isEmpty())
            assertMigratedFixture(driver, SqlClassesDaosFactory.create(driver, initializeSchema = false))
        }
    }

    @Test
    fun sql_migration_with_foreign_keys_off() = runBlocking {
        SqlClassesDaosFactory.inMemoryDriver(foreignKeys = false).use { driver ->
            createLegacyDatabase(driver)
            assertEquals(0L, driver.queryLong("PRAGMA foreign_keys"))

            Database(driver).transaction { Database.Schema.migrate(driver, 4, 5).await() }

            driver.execute(null, "PRAGMA foreign_keys = ON", 0).await()
            assertTrue(driver.queryRows("PRAGMA foreign_key_check", columns = 4).isEmpty())
            assertMigratedFixture(driver, SqlClassesDaosFactory.create(driver, initializeSchema = false))
        }
    }

    /** Migrated student ids contain `/`, which the server does not allow in a key. */
    @Test
    fun migrated_ids_become_server_keys_and_back() = runBlocking {
        SqlClassesDaosFactory.inMemoryDriver().use { driver ->
            createLegacyDatabase(driver)
            driver.execute(null, "PRAGMA user_version = 4", 0).await()
            DatabaseSchemaInitializer(driver).initSchema()
            val daos = SqlClassesDaosFactory.create(driver, initializeSchema = false)
            val students = daos.studentDao.getAllStudents().first()
            val evaluations = daos.evaluationDao.getAllEvaluations().first()
            val grades = daos.gradeDao.getGradesForEvaluations(evaluations.map { it.id }).first()

            val studentKeys = students.map { RowKey(SyncCollectionType.Students, persistentListOf(it.id)) }
            val memberKeys = daos.classDao.getAllClasses().first().flatMap { schoolClass ->
                schoolClass.studentIds.map { RowKey(SyncCollectionType.ClassMembers, persistentListOf(schoolClass.id, it)) }
            }
            val rosterKeys = evaluations.flatMap { evaluation ->
                evaluation.students.map { RowKey(SyncCollectionType.RosterRows, persistentListOf(evaluation.id, it.student.id)) }
            }
            val gradeKeys = grades.map {
                RowKey(SyncCollectionType.CriterionGrades, persistentListOf(it.evaluationId, it.studentId, it.criterionId))
            }

            assertEquals(
                listOf("e1!2Fs0", "e1!2Fs1", "e1!2Fs2", "e1!2Fs3", "e2!2Ft2", "e3!2Fu1", "e4!2Fv1", "e6!2Fw3")
                    .map { "students~$it" },
                studentKeys.map(::encoded),
            )
            assertEquals("classMembers~class-e1~e1!2Fs0", encoded(memberKeys.first()))
            assertEquals("rosterRows~e1~e1!2Fs0", encoded(rosterKeys.first()))
            assertEquals("criterionGrades~e1~e1!2Fs0~c1", encoded(gradeKeys.first()))
            (studentKeys + memberKeys + rosterKeys + gradeKeys).forEach {
                assertEquals(it.right(), RowKeyCodec.decode(encoded(it)))
            }
        }
    }

    private fun encoded(key: RowKey): String = RowKeyCodec.encode(key).getOrElse { error("not encodable: $it") }

    @Test
    fun sql_migrated_schema_equals_fresh_schema() = runBlocking {
        SqlClassesDaosFactory.inMemoryDriver().use { migrated ->
            Database.Schema.migrate(migrated, 3, 5).await()
            SqlClassesDaosFactory.inMemoryDriver().use { fresh ->
                Database.Schema.create(fresh).await()
                classesTables.forEach { table ->
                    assertEquals(fresh.schemaOf(table), migrated.schemaOf(table), "table=$table")
                }
            }
            val helperTables = migrated.queryRows("SELECT name FROM sqlite_master WHERE name LIKE 'migration_%'", columns = 1)
            assertTrue(helperTables.isEmpty())
        }
    }

    @Test
    fun sql_migration_empty_database() = runBlocking {
        SqlClassesDaosFactory.inMemoryDriver().use { driver ->
            Database.Schema.migrate(driver, 3, 4).await()
            driver.execute(null, "PRAGMA user_version = 4", 0).await()

            DatabaseSchemaInitializer(driver).initSchema()

            val daos = SqlClassesDaosFactory.create(driver, initializeSchema = false)
            assertTrue(daos.classDao.getAllClasses().first().isEmpty())
            assertTrue(daos.studentDao.getAllStudents().first().isEmpty())
            assertTrue(daos.evaluationDao.getAllEvaluations().first().isEmpty())
            assertEquals(5L, driver.queryLong("PRAGMA user_version"))
        }
    }

    /** Version-4 tables come from the real 3.sqm; the rows are the fixture in its old (per-evaluation) shape. */
    private suspend fun createLegacyDatabase(driver: JdbcSqliteDriver) {
        Database.Schema.migrate(driver, 3, 4).await()
        driver.execute(
            null,
            "INSERT INTO rubric (id, name, grade_scale_id, level_mode_type) VALUES ('r1', 'Oral', 'de', 'ONE_PER_GRADE')",
            0,
        ).await()
        driver.execute(
            null,
            "INSERT INTO criterion (id, rubric_id, name, weight, position) VALUES ('c1', 'r1', 'One', 0.5, 0), ('c2', 'r1', 'Two', 0.5, 1)",
            0,
        ).await()
        LegacyClassesFixture.evaluations.forEach { legacy ->
            driver.execute(null, "INSERT INTO evaluation (id, rubric_id, name, group_name) VALUES (?, 'r1', ?, ?)", 3) {
                bindString(0, legacy.id)
                bindString(1, "N${legacy.id}")
                bindString(2, legacy.groupName)
            }.await()
            legacy.students.forEachIndexed { position, student ->
                driver.execute(null, "INSERT INTO evaluation_student (evaluation_id, student_id, name, position) VALUES (?, ?, ?, ?)", 4) {
                    bindString(0, legacy.id)
                    bindString(1, student.id)
                    bindString(2, student.name)
                    bindLong(3, position.toLong())
                }.await()
            }
        }
        LegacyClassesFixture.legacyGrades.forEach { grade ->
            driver.execute(
                null,
                "INSERT INTO criterion_grade (evaluation_id, student_id, criterion_id, level_key) VALUES (?, ?, ?, ?)",
                4,
            ) {
                bindString(0, grade.evaluationId)
                bindString(1, grade.studentId)
                bindString(2, grade.criterionId)
                bindString(3, grade.levelKey)
            }.await()
        }
    }

    private suspend fun assertMigratedFixture(driver: JdbcSqliteDriver, daos: ClassesDaos) {
        assertEquals(LegacyClassesFixture.expectedClasses, daos.classDao.getAllClasses().first())
        assertEquals(LegacyClassesFixture.expectedStudents, daos.studentDao.getAllStudents().first())
        val evaluations = daos.evaluationDao.getAllEvaluations().first()
        assertEquals(LegacyClassesFixture.expectedClassIdByEvaluation, evaluations.associate { it.id to it.classId })
        assertEquals(
            LegacyClassesFixture.expectedRosters,
            evaluations.associate { it.id to driver.studentIdsByPosition(it.id) },
        )
        assertEquals(
            LegacyClassesFixture.expectedRosters.mapValues { (_, studentIds) ->
                LegacyClassesFixture.expectedStudents.filter { it.id in studentIds }
            },
            evaluations.associate { it.id to it.students.map { roster -> roster.student } },
        )
        assertTrue(evaluations.flatMap { it.students }.none { it.leftClass })
        assertEquals(listOf("Ne1", "Ne2", "Ne3", "Ne4", "Ne5", "Ne6"), evaluations.map { it.name })
        assertEquals(LegacyClassesFixture.expectedGrades, daos.gradeDao.getGradesForEvaluations(evaluations.map { it.id }).first())
    }

    /** Read from the table, because the DAO returns rosters in creation order, not by the migrated positions. */
    private suspend fun JdbcSqliteDriver.studentIdsByPosition(evaluationId: String): List<String?> =
        queryRows("SELECT student_id FROM evaluation_student WHERE evaluation_id = '$evaluationId' ORDER BY position", columns = 1)
            .map { it.single() }

    /** Column, foreign-key and index shape; raw sqlite_master SQL is not compared because RENAME rewrites it. */
    private suspend fun JdbcSqliteDriver.schemaOf(table: String): List<List<String?>> {
        val indexes = queryRows("PRAGMA index_list($table)", columns = 5).sortedBy { it[1] }.flatMap { index ->
            val name = index[1].orEmpty()
            val comparableName = if (name.startsWith("sqlite_autoindex_")) "autoindex" else name
            listOf(listOf(comparableName, index[2], index[3])) + queryRows("PRAGMA index_info($name)", columns = 3)
        }
        return queryRows("PRAGMA table_info($table)", columns = 6) + queryRows("PRAGMA foreign_key_list($table)", columns = 8) + indexes
    }

    private suspend fun JdbcSqliteDriver.queryLong(sql: String): Long = queryRows(sql, columns = 1).single().single()!!.toLong()

    private suspend fun JdbcSqliteDriver.queryRows(sql: String, columns: Int): List<List<String?>> = executeQuery(
        identifier = null,
        sql = sql,
        mapper = { cursor ->
            // The JDBC driver is synchronous, so cursor.next() is always an immediate QueryResult.Value.
            QueryResult.Value(
                generateSequence { if (cursor.next().value) (0 until columns).map { cursor.getString(it) } else null }.toList(),
            )
        },
        parameters = 0,
    ).await()
}
