package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.store
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import kotlinx.coroutines.runBlocking
import java.sql.SQLException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** The sync tables and triggers (#107) on a new database and after 8.sqm and 9.sqm. Android upgrades with foreign keys off, the others with them on. */
class SyncTablesTest {

    /** Runs [block] on a new database and on one upgraded from each earlier version that holds a teacher's data. */
    private fun syncTablesTest(block: suspend (driver: JdbcSqliteDriver, case: String) -> Unit) =
        listOf(false, true).forEach { foreignKeys ->
            runBlocking {
                SqlClassesDaosFactory.inMemoryDriver(foreignKeys).use { driver ->
                    DatabaseSchemaInitializer(driver).initSchema()
                    block(driver, "new, foreignKeys=$foreignKeys")
                }
                (1L..10L).forEach { version ->
                    OldDatabase.create(version, foreignKeys).use { driver ->
                        storeTeacherData(driver, version)
                        DatabaseSchemaInitializer(driver).initSchema()
                        block(driver, "from $version, foreignKeys=$foreignKeys")
                    }
                }
            }
        }

    @Test
    fun a_database_starts_with_capture_off_and_empty_tables() = syncTablesTest { driver, case ->
        assertEquals("11", driver.value("PRAGMA user_version"), case)
        assertTrue(driver.rows("PRAGMA foreign_key_check").isEmpty(), case)
        assertEquals(listOf(INITIAL_STATE), driver.rows("SELECT * FROM sync_state"), case)
        (SYNC_TABLES - "sync_state").forEach { table ->
            assertEquals("0", driver.value("SELECT COUNT(*) FROM $table"), "$table $case")
        }
    }

    @Test
    fun the_upgrade_changes_no_stored_row() = runBlocking {
        OldDatabase.create(version = 8).use { driver ->
            storeTeacherData(driver, version = 8)
            val before = driver.dump()

            DatabaseSchemaInitializer(driver).initSchema()

            val after = driver.dump()
            val added = SYNC_TABLES + "share_origin" // 10.sqm
            assertEquals(before, after - added)
            assertEquals(before.keys + added, after.keys)
        }
    }

    /** Whole statements: a lost AUTOINCREMENT, CHECK, index condition or compared column of a trigger shows nowhere else. */
    @Test
    fun an_upgraded_database_has_the_statements_of_a_new_one() = runBlocking {
        val upgraded = OldDatabase.create(version = 8).use { driver ->
            DatabaseSchemaInitializer(driver).initSchema()
            driver.syncStatements()
        }
        val new = SqlClassesDaosFactory.inMemoryDriver().use { driver ->
            DatabaseSchemaInitializer(driver).initSchema()
            driver.syncStatements()
        }

        val triggers = SyncedTable.entries.flatMap { synced -> listOf("insert", "update", "delete").map { "sync_${synced.table}_$it" } }
        assertEquals(SYNC_TABLES + SYNC_INDEXES + "sync_mark" + "sync_mark_insert" + triggers, new.keys)
        assertEquals(new, upgraded)
    }

    @Test
    fun the_state_has_exactly_one_row() = syncTablesTest { driver, case ->
        listOf(1, 2).forEach { row ->
            assertFailsWith<SQLException>("row $row, $case") { driver.sql("INSERT INTO sync_state (only_row) VALUES ($row)") }
        }
        assertEquals(listOf(INITIAL_STATE), driver.rows("SELECT * FROM sync_state"), case)
    }

    @Test
    fun a_row_has_at_most_one_pending_entry() = syncTablesTest { driver, case ->
        val otherKeys = listOf(
            "'rosterRows', 'e1', 's1', ''",
            "'criterionGrades', 'e2', 's1', 'c1'",
            "'criterionGrades', 'e1', 's2', 'c1'",
            "'criterionGrades', 'e1', 's1', 'c2'",
        )
        otherKeys.forEach { driver.insertSyncable(it, SyncableStatus.PENDING) }
        driver.insertSyncable(KEY, SyncableStatus.PENDING)

        val refusal = assertFailsWith<SQLException>(case) { driver.insertSyncable(KEY, SyncableStatus.PENDING) }

        assertContains(refusal.message.orEmpty(), "UNIQUE constraint failed")
        assertEquals("5", driver.value("SELECT COUNT(*) FROM syncable"), case)
    }

    @Test
    fun every_other_status_can_stand_beside_a_pending_entry() = syncTablesTest { driver, case ->
        val otherStatuses = SyncableStatus.entries - SyncableStatus.PENDING
        driver.insertSyncable(KEY, SyncableStatus.PENDING)
        repeat(2) { otherStatuses.forEach { driver.insertSyncable(KEY, it) } }

        assertEquals(
            listOf(SyncableStatus.PENDING.name) + (otherStatuses + otherStatuses).map { it.name },
            driver.statuses(),
            case,
        )
    }

    /** What the engine (#110) must do when a batch goes back: the edit made while sending already stands for the row. */
    @Test
    fun a_sending_entry_goes_back_to_pending_only_when_there_is_none() = syncTablesTest { driver, case ->
        driver.insertSyncable(KEY, SyncableStatus.SENDING)
        driver.insertSyncable(KEY, SyncableStatus.PENDING)
        driver.insertSyncable("'students', 's1', '', ''", SyncableStatus.SENDING)

        assertFailsWith<SQLException>(case) { driver.sql(SENDING_TO_PENDING) }
        assertEquals(listOf("SENDING", "PENDING", "SENDING"), driver.statuses(), case)

        driver.sql(
            "DELETE FROM syncable WHERE status = 'SENDING' AND EXISTS (SELECT 1 FROM syncable AS edit WHERE edit.status = 'PENDING' " +
                "AND edit.collection = syncable.collection AND edit.k1 = syncable.k1 AND edit.k2 = syncable.k2 AND edit.k3 = syncable.k3)",
        )
        driver.sql(SENDING_TO_PENDING)

        assertEquals(
            listOf("2" to "criterionGrades", "3" to "students"),
            driver.rows("SELECT id, collection FROM syncable WHERE status = 'PENDING' ORDER BY id")
                .map { it.getValue("id") to it.getValue("collection") },
            case,
        )
        assertEquals("2", driver.value("SELECT COUNT(*) FROM syncable"), case)
    }

    private suspend fun storeTeacherData(driver: SqlDriver, version: Long) {
        driver.store(OldRubricWorld.scales)
        if (version >= 4L) OldRubricWorld.store(driver, version)
    }

    private suspend fun SqlDriver.insertSyncable(key: String, status: SyncableStatus) =
        sql("INSERT INTO syncable (collection, k1, k2, k3, status, created_at) VALUES ($key, '${status.name}', 0)")

    private suspend fun SqlDriver.statuses(): List<String?> = rows("SELECT status FROM syncable ORDER BY id").map { it["status"] }

    /** Without comments and line breaks, which the migrations do not share with the .sq files. */
    private suspend fun SqlDriver.syncStatements(): Map<String?, String> =
        rows(
            "SELECT name, sql FROM sqlite_master WHERE (name LIKE 'sync%' OR name LIKE 'idx_sync%') AND sql IS NOT NULL",
        ).associate { row ->
            row["name"] to row.getValue("sql")!!.replace(Regex("--.*"), "").replace(Regex("\\s+"), " ")
        }

    private companion object {
        const val KEY = "'criterionGrades', 'e1', 's1', 'c1'"
        const val SENDING_TO_PENDING = "UPDATE syncable SET status = 'PENDING' WHERE status = 'SENDING'"
        val SYNC_TABLES = setOf("syncable", "sync_batch", "sync_row", "sync_parked", "sync_state")
        val SYNC_INDEXES = setOf("idx_syncable_key", "idx_syncable_status", "idx_syncable_one_pending")
        val INITIAL_STATE = mapOf(
            "only_row" to "1",
            "capture" to "0",
            "mode" to "LOCAL_ONLY",
            "uid" to null,
            "device_id" to null,
            "next_seq" to "1",
            "epoch" to null,
            "cursor" to "0",
            "last_synced_at" to null,
        )
    }
}
