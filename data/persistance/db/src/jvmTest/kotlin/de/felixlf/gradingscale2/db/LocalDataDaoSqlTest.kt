package de.felixlf.gradingscale2.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.turbine.test
import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.DatabaseSchemaInitializer
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataDaoImpl
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataRemovalMark
import de.felixlf.gradingscale2.entities.daos.localdata.LocalDataSql
import de.felixlf.gradingscale2.entities.daos.localdata.OldCopiesLeftMark
import de.felixlf.gradingscale2.entities.daos.localdata.OldDataCopies
import de.felixlf.gradingscale2.entities.daos.wasRemoved
import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview
import de.felixlf.gradingscale2.entities.models.account.LocalDataResult
import de.felixlf.gradingscale2.entities.models.account.SignedOutRemoval
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.oldapp.OldAppImportMarker
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** What a deleted account leaves behind, on real SQLite: removed as a whole, or kept as a whole without the account. */
class LocalDataDaoSqlTest {
    /** Kept by a removal, with the reason. Every other table has to be empty, also one that is added later. */
    private val keptTables = mapOf(
        "sync_state" to "one row with the defaults",
        "account_data_removed" to "the mark of the removal",
        "web_storage_migration" to "or the web copy would bring the old data back",
        "old_app_import" to "or the data of the replaced app would come back",
        "hidden_share" to "what the teacher does not want to see belongs to the device (#298)",
        "blocked_sharer" to "as hidden_share",
    )

    private val syncTables = setOf("syncable", "sync_batch", "sync_row", "sync_parked", "sync_state", "sync_notice", "sync_device")

    private fun daoOf(driver: SqlDriver, oldCopies: OldDataCopies = OldDataCopies { Some(Unit) }): LocalDataDao {
        val database = Database(driver)
        val queries = database.localDataQueries
        return LocalDataDaoImpl(
            queries,
            LocalDataSql(queries),
            LocalDataRemovalMark(driver),
            OldAppImportMarker(driver),
            oldCopies,
            database.syncLocalDataQueries,
            OldCopiesLeftMark(driver),
            SqlTestDispatchers,
        )
    }

    /** The data of [CaptureWorld], synced as [owner] and with unsent changes, so that no table is empty. */
    private fun syncedTest(
        owner: String? = "uid-a",
        block: suspend CaptureWorld.(LocalDataDao) -> Unit,
    ) = listOf(true, false).forEach { foreignKeys ->
        CaptureWorld.captureTest(foreignKeys) {
            listOf(
                "INSERT INTO built_in_scales_created VALUES (1)",
                "INSERT INTO share_origin VALUES ('share-1', 'DE', 'Köln', 5)",
                "INSERT INTO hidden_share VALUES ('share-2', 'rubrics', 'Oral exam', 6)",
                "INSERT INTO blocked_sharer VALUES ('code-1', 'R. Klein', 'Oral exam', 7)",
                "INSERT INTO sync_batch (id, seq, body) VALUES ('b1', 4, 'Ana')",
                "INSERT INTO sync_row (collection, k1, rev, body) VALUES ('classes', 'k1', 7, 'Ana')",
                "INSERT INTO sync_parked VALUES ('students~x', 3, 'Ana', 'REFUSED', '1')",
                "INSERT INTO sync_parked VALUES ('lost:criterionGrades~e1~ana~x', 0, 'Ana', 'LOST_CRITERION', '')",
                "INSERT INTO sync_notice VALUES (3, 'DELETED_ELSEWHERE', 'students~x', 'Ana', 'd2', 0, 1)",
                "INSERT INTO sync_notice VALUES (4, 'GRADES_SET_ASIDE', 'rubrics~r1', '{}', 'd2', 1, 1)",
                "INSERT INTO sync_device VALUES ('d2', 'Pixel 8', 'phone', 5)",
                "CREATE TABLE web_storage_migration (id INTEGER PRIMARY KEY NOT NULL)",
                "INSERT INTO web_storage_migration VALUES (1)",
                "CREATE TABLE old_app_import (id INTEGER PRIMARY KEY NOT NULL)",
                "INSERT INTO old_app_import VALUES (1)",
                "UPDATE sync_state SET capture = 1, mode = 'ACTIVE', device_id = 'd', next_seq = 5, " +
                    "epoch = 2, cursor = 9, last_synced_at = 8, installation_id = 'i', resync = 'OLD_COPY', resync_epoch = 2",
                "INSERT INTO syncable (collection, k1, status, created_at, old_base) VALUES ('rubrics', 'r1', 'OLD_COPY', 0, '{}')",
            ).forEach { driver.sql(it) }
            owns(owner)
            daos.studentDao.upsertStudents(listOf(Student("gus", "Gus"))).assertWritten()
            assertEquals(emptyList(), driver.dump().filterValues { it.isEmpty() }.keys.toList(), "a table is not seeded")
            block(daoOf(driver))
        }
    }

    private suspend fun CaptureWorld.owns(uid: String?) = driver.sql("UPDATE sync_state SET uid = ${uid?.let { "'$it'" } ?: "NULL"}")

    private fun freshState(): List<Map<String, String?>> = runBlocking {
        SqlClassesDaosFactory.inMemoryDriver().use { driver ->
            DatabaseSchemaInitializer(driver).initSchema()
            driver.rows("SELECT * FROM sync_state")
        }
    }

    @Test
    fun a_removal_empties_every_table_that_is_not_kept_on_purpose() = listOf("uid-a", null).forEach { owner ->
        syncedTest(owner) { dao ->
            assertEquals(Some(LocalDataResult.Done), dao.removeAll("uid-a"))

            val stored = driver.dump()
            assertEquals(keptTables.keys, stored.filterValues { it.isNotEmpty() }.keys)
            assertEquals(freshState(), driver.rows("SELECT * FROM sync_state"))
            assertEquals(Some(true), dao.wasRemoved("uid-a"))
            assertEquals(Some(false), dao.wasRemoved("uid-b"))
        }
    }

    @Test
    fun old_copies_go_only_after_a_committed_removal_for_that_account() = syncedTest { _ ->
        var removals = 0
        val dao = daoOf(driver) { Some(Unit).also { removals++ } }
        driver.failOn = "DELETE FROM student"
        assertEquals(None, dao.removeAll("uid-a"))
        driver.failOn = null
        assertEquals(Some(false), dao.endRemoval("uid-a"))
        dao.removeAll("uid-a").assertWritten()
        assertEquals(Some(true), dao.wasRemoved("uid-a"))
        assertEquals(Some(false), dao.endRemoval("uid-b"))
        assertEquals(0, removals)

        assertEquals(Some(true), dao.endRemoval("uid-a"))
        assertEquals(1, removals)
    }

    @Test
    fun keeping_the_data_keeps_the_old_copies() = syncedTest { _ ->
        var removals = 0
        val dao = daoOf(driver) { Some(Unit).also { removals++ } }

        dao.leaveAccount("uid-a").assertWritten()

        assertEquals(Some(false), dao.endRemoval("uid-a"))
        assertEquals(0, removals)
    }

    /** The data is gone, so a copy that stays must not look like a removal that failed. */
    @Test
    fun old_copies_that_stay_are_a_failure_of_the_clean_up_only() = syncedTest { _ ->
        var isStuck = true
        val dao = daoOf(driver) { if (isStuck) None else Some(Unit) }
        dao.removeAll("uid-a").assertWritten()

        assertEquals(None, dao.endRemoval("uid-a"))
        assertEquals(Some(true), dao.wasRemoved("uid-a"))

        isStuck = false
        assertEquals(Some(true), dao.endRemoval("uid-a"))
    }

    /** An import that never succeeded has no marker of its own. */
    @Test
    fun a_removal_ends_the_import_of_the_old_app_also_if_that_never_succeeded() = syncedTest { dao ->
        driver.sql("DROP TABLE old_app_import")

        dao.removeAll("uid-a").assertWritten()

        assertTrue(OldAppImportMarker(driver).isSet())
    }

    /** A tombstone could reach another account later and delete its data. */
    @Test
    fun capture_is_off_before_the_first_row_is_deleted() = syncedTest { dao ->
        driver.writes.clear()
        val stopAfterTeacherData = "CREATE TABLE IF NOT EXISTS account_data_removed"
        var marksBeforeCommit: String? = null
        driver.onWrite = { _, sql ->
            if (stopAfterTeacherData in sql) marksBeforeCommit = runBlocking { driver.value("SELECT COUNT(*) FROM syncable") }
        }

        assertEquals(Some(LocalDataResult.Done), dao.removeAll("uid-a"))

        assertEquals("0", marksBeforeCommit)
        assertTrue(driver.writes.first().contains("sync_state"), driver.writes.first())
    }

    @Test
    fun a_failure_at_any_write_changes_nothing() = syncedTest { dao ->
        val before = driver.dump()
        val writesNeeded = (0..200).firstOrNull { writes ->
            driver.writesLeft = writes
            val isRemoved = dao.removeAll("uid-a").isSome()
            driver.writesLeft = Int.MAX_VALUE
            if (!isRemoved) {
                assertEquals(before, driver.dump(), "stopped after $writes writes")
                assertEquals(Some(false), dao.wasRemoved("uid-a"))
            }
            isRemoved
        }
        assertTrue(writesNeeded != null && writesNeeded > 20, "$writesNeeded")
    }

    @Test
    fun data_of_another_account_stays() = syncedTest { dao ->
        assertEquals("uid-a", dao.getOverview().getOrNull()?.syncedUid)
        owns("uid-b")
        val before = driver.dump()

        assertEquals(Some(LocalDataResult.OtherAccount), dao.removeAll("uid-a"))
        assertEquals(Some(LocalDataResult.OtherAccount), dao.leaveAccount("uid-a"))

        assertEquals(before, driver.dump())
        assertEquals(Some(false), dao.wasRemoved("uid-a"))
    }

    @Test
    fun a_second_call_does_not_remove_what_was_made_since() = syncedTest { dao ->
        dao.removeAll("uid-a").assertWritten()
        scaleDao.upsertGradeScale(CaptureWorld.scaleA).assertWritten()
        daos.seedClass("new", "10a", CaptureWorld.ana).assertWritten()
        val before = driver.dump()

        assertEquals(Some(LocalDataResult.Done), dao.removeAll("uid-a"))

        assertEquals(before, driver.dump())
        assertNotEquals("0", driver.value("SELECT sort_key FROM school_class"))
    }

    /** The stored deletion does not change with the commit, so its observers depend on this. */
    @Test
    fun the_mark_is_told_when_it_comes_and_goes() = syncedTest { dao ->
        dao.observeRemoval("uid-a").test {
            assertEquals(Some(false), awaitItem())
            driver.failOn = "DELETE FROM student"
            assertEquals(None, dao.removeAll("uid-a"))
            driver.failOn = null
            expectNoEvents()

            dao.removeAll("uid-a").assertWritten()
            assertEquals(Some(true), awaitItem())

            dao.forgetRemoval().assertWritten()
            assertEquals(Some(false), awaitItem())
        }
    }

    /** The mark of the first deletion would make the second one keep everything and say that it was removed. */
    @Test
    fun the_same_account_can_be_removed_twice() = syncedTest { dao ->
        assertEquals(Some(Unit), dao.forgetRemoval())
        dao.removeAll("uid-a").assertWritten()
        daos.seedClass("new", "10a", CaptureWorld.ana).assertWritten()

        assertEquals(Some(Unit), dao.forgetRemoval())
        assertEquals(Some(false), dao.wasRemoved("uid-a"))
        assertEquals(Some(LocalDataResult.Done), dao.removeAll("uid-a"))

        assertEquals("0", driver.value("SELECT COUNT(*) FROM student"))
    }

    @Test
    fun the_mark_of_one_account_does_not_protect_the_data_of_the_next() = syncedTest { dao ->
        dao.removeAll("uid-a").assertWritten()
        daos.seedClass("new", "10a", CaptureWorld.ana).assertWritten()

        assertEquals(Some(LocalDataResult.Done), dao.removeAll("uid-b"))

        assertEquals("0", driver.value("SELECT COUNT(*) FROM student"))
        assertEquals(listOf("uid-b"), driver.rows("SELECT uid FROM account_data_removed").map { it["uid"] })
    }

    @Test
    fun open_lists_see_a_removal() = listOf<CaptureWorld.() -> Flow<List<Any>>>(
        { scaleDao.getGradeScales() },
        { weightedDao.getAllWeightedGrades() },
        { daos.rubricDao.getRubrics() },
        { daos.classDao.getAllClasses() },
        { daos.studentDao.getAllStudents() },
    ).forEach { listOf ->
        CaptureWorld.captureTest {
            listOf().test {
                assertTrue(awaitItem().isNotEmpty())
                daoOf(driver).removeAll("uid-a").assertWritten()
                assertTrue(awaitItem().isEmpty())
                cancelAndIgnoreRemainingEvents()
            }
        }
    }

    @Test
    fun the_built_in_scales_come_back_as_after_an_installation() = syncedTest { dao ->
        dao.removeAll("uid-a").assertWritten()

        assertEquals(Some(false), scaleDao.areBuiltInGradeScalesCreated())
        scaleDao.createBuiltInGradeScales(persistentListOf(CaptureWorld.scaleB, CaptureWorld.scaleA)).assertWritten()

        assertEquals(
            listOf("scale-b" to "1", "scale-a" to "2"),
            driver.rows("SELECT id, sort_key FROM grade_scale ORDER BY sort_key").map { it["id"] to it["sort_key"] },
        )
        assertEquals("0", driver.value("SELECT COUNT(*) FROM syncable"))
    }

    @Test
    fun a_lost_state_row_does_not_stop_a_removal_and_comes_back() = syncedTest { dao ->
        driver.sql("DELETE FROM sync_state")

        assertEquals(Some(LocalDataResult.Done), dao.removeAll("uid-a"))

        assertEquals(freshState(), driver.rows("SELECT * FROM sync_state"))
        assertEquals("0", driver.value("SELECT COUNT(*) FROM student"))
    }

    @Test
    fun leaving_the_account_keeps_the_data_byte_for_byte() = syncedTest { dao ->
        val before = driver.dump()

        assertEquals(Some(LocalDataResult.Done), dao.leaveAccount("uid-a"))

        val after = driver.dump()
        assertEquals(before - syncTables, after - syncTables)
        assertEquals(setOf("sync_state", "sync_parked", "sync_notice"), syncTables.filter { after.getValue(it).isNotEmpty() }.toSet())
        assertEquals(freshState(), driver.rows("SELECT * FROM sync_state"))
    }

    /** This device has the only copy of them. */
    @Test
    fun leaving_the_account_keeps_the_grades_that_were_set_aside_and_their_notice() = syncedTest { dao ->
        val setAside = driver.rows("SELECT * FROM sync_parked WHERE reason = 'LOST_CRITERION'")
        val notice = driver.rows("SELECT * FROM sync_notice WHERE kind = 'GRADES_SET_ASIDE'").single()

        dao.leaveAccount("uid-a").assertWritten()

        assertEquals(setAside, driver.rows("SELECT * FROM sync_parked"))
        assertEquals(listOf(notice + ("device_id" to null)), driver.rows("SELECT * FROM sync_notice"))
    }

    /** No pull tidies up any more. */
    @Test
    fun after_leaving_a_deletion_takes_the_grades_that_were_set_aside_along() = listOf<suspend CaptureWorld.() -> Unit>(
        { daos.studentDao.deleteStudent("ana").assertWritten() },
        { daos.evaluationDao.deleteEvaluation("e1").assertWritten() },
        { daos.deleteRubricWithEvaluations("r1").assertWritten() },
    ).forEach { delete ->
        syncedTest { dao ->
            dao.leaveAccount("uid-a").assertWritten()
            driver.sql("INSERT INTO sync_parked VALUES ('lost:criterionGrades~e3~ben~x', 0, 'Ben', 'LOST_CRITERION', '')")

            delete()

            assertEquals(listOf("lost:criterionGrades~e3~ben~x"), driver.rows("SELECT row_key FROM sync_parked").map { it["row_key"] })
        }
    }

    @Test
    fun a_failed_leaving_changes_nothing() = syncedTest { dao ->
        val before = driver.dump()
        driver.failOn = "DELETE FROM sync_parked"

        assertEquals(None, dao.leaveAccount("uid-a"))

        assertEquals(before, driver.dump())
    }

    @Test
    fun leaving_changes_nothing_when_the_data_was_never_synced() = syncedTest(owner = null) { dao ->
        val before = driver.dump()

        assertEquals(Some(LocalDataResult.Done), dao.leaveAccount("uid-a"))

        assertEquals(before, driver.dump())
    }

    /** The rows of [syncedTest] which only this device has: what the teacher is asked about before a removal. */
    private suspend fun LocalDataDao.unsent(): Int = observeUnsentChanges().first()

    /** The old data only where a test is about it. */
    private suspend fun LocalDataDao.remove(uid: String, confirmedUnsent: Int, losesOldData: Boolean = false) =
        removeAfterSignOut(uid, confirmedUnsent, losesOldData)

    private fun oldAppCopies(isThere: () -> Boolean = { true }, onRemove: () -> Unit = {}) = object : OldDataCopies {
        override suspend fun remove() = Some(Unit).also { onRemove() }

        override fun hasOldAppDatabase() = isThere()
    }

    @Test
    fun a_sign_out_removal_takes_what_a_deletion_takes_and_leaves_no_mark_of_one() = syncedTest { dao ->
        driver.sql("DROP TABLE old_app_import")

        assertEquals(Some(SignedOutRemoval.Removed), dao.remove("uid-a", dao.unsent()))

        // The two markers have no rows: that they are there says it all
        val stored = driver.dump()
        assertEquals(
            setOf("sync_state", "web_storage_migration", "hidden_share", "blocked_sharer"),
            stored.filterValues { it.isNotEmpty() }.keys,
        )
        assertTrue("signed_out_old_copies" in stored.keys)
        assertEquals(freshState(), driver.rows("SELECT * FROM sync_state"))
        assertEquals(Some(false), dao.wasRemoved("uid-a"))
    }

    /** Failed, still reading, or left out when another account replaced the data: it is in no list and in no account. */
    @Test
    fun data_of_the_replaced_app_that_was_never_imported_needs_a_yes() = listOf<suspend (OldAppImportMarker) -> Unit>(
        { },
        { it.setByReplacement() },
    ).forEach { leaveOut ->
        syncedTest { _ ->
            driver.sql("DROP TABLE old_app_import")
            leaveOut(OldAppImportMarker(driver))
            var removals = 0
            val dao = daoOf(driver, oldAppCopies(onRemove = { removals++ }))
            val before = driver.dump()
            assertEquals(Some(true), dao.hasUnimportedOldData())

            assertEquals(Some(SignedOutRemoval.Refused), dao.remove("uid-a", Int.MAX_VALUE))
            assertEquals(Some(Unit), dao.endSignOutRemoval())

            assertEquals(before, driver.dump(), "the marker neither")
            assertEquals(0, removals)

            assertEquals(Some(SignedOutRemoval.Removed), dao.remove("uid-a", Int.MAX_VALUE, losesOldData = true))
            assertTrue(OldAppImportMarker(driver).isSet(), "the import must not bring back what the teacher gave up")
            assertEquals(Some(false), dao.hasUnimportedOldData(), "nobody is asked twice, also if the file cannot be deleted")
            assertEquals(Some(Unit), dao.endSignOutRemoval())
            assertEquals(1, removals)
        }
    }

    @Test
    fun after_an_import_or_without_the_old_app_nothing_is_asked() = listOf(true, false).forEach { wasImported ->
        syncedTest { _ ->
            if (!wasImported) driver.sql("DROP TABLE old_app_import")
            // A replacement of data that was imported leaves nothing out
            if (wasImported) OldAppImportMarker(driver).setByReplacement()
            val dao = daoOf(driver, oldAppCopies(isThere = { wasImported }))

            assertEquals(Some(false), dao.hasUnimportedOldData())
            assertEquals(Some(SignedOutRemoval.Removed), dao.remove("uid-a", Int.MAX_VALUE))
            assertTrue(OldAppImportMarker(driver).isSet())
        }
    }

    @Test
    fun a_sign_out_removes_nothing_that_is_not_the_data_of_that_account() = listOf("uid-b", null).forEach { owner ->
        syncedTest(owner) { dao ->
            val before = driver.dump()

            assertEquals(Some(SignedOutRemoval.Refused), dao.remove("uid-a", Int.MAX_VALUE))

            assertEquals(before, driver.dump())
        }
    }

    @Test
    fun a_sign_out_removes_nothing_if_more_would_be_lost_than_was_confirmed() = syncedTest { dao ->
        val confirmed = dao.unsent()
        val before = driver.dump()

        assertEquals(Some(SignedOutRemoval.Refused), dao.remove("uid-a", confirmed - 1))

        assertEquals(before, driver.dump())
        daos.studentDao.upsertStudents(listOf(Student("hal", "Hal"))).assertWritten()
        assertEquals(confirmed + 1, dao.unsent())
        assertEquals(Some(SignedOutRemoval.Refused), dao.remove("uid-a", confirmed))
        assertEquals(Some(SignedOutRemoval.Removed), dao.remove("uid-a", confirmed + 1))
    }

    @Test
    fun unsent_changes_are_waiting_frozen_and_refused_rows_once_each_and_grades_set_aside() = syncedTest { dao ->
        driver.sql("DELETE FROM syncable")
        assertEquals(1, dao.unsent(), "the grade that was set aside")

        listOf("PENDING", "SENDING", "SENT", "UNKNOWN", "FAILED", "DISCARDED").forEachIndexed { index, status ->
            driver.sql(
                "INSERT INTO syncable (collection, k1, status, created_at) VALUES ('students', 's$index', '$status', 1)",
            )
        }
        driver.sql("INSERT INTO syncable (collection, k1, status, created_at) VALUES ('students', 's1', 'PENDING', 1)")

        assertEquals(6, dao.unsent())
        assertEquals(Some(SignedOutRemoval.Refused), dao.remove("uid-a", 5))
    }

    @Test
    fun only_grades_set_aside_are_something_to_lose() = syncedTest { dao ->
        driver.sql("DELETE FROM syncable")

        assertEquals(Some(SignedOutRemoval.Refused), dao.remove("uid-a", 0))
        assertEquals(Some(SignedOutRemoval.Removed), dao.remove("uid-a", 1))
    }

    @Test
    fun nothing_is_unsent_without_an_owner_and_the_number_follows_the_owner() = syncedTest(owner = null) { dao ->
        dao.observeUnsentChanges().test {
            assertEquals(0, awaitItem(), "also with grades set aside")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun the_number_of_unsent_changes_follows_the_data() = syncedTest { dao ->
        dao.observeUnsentChanges().test {
            val before = awaitItem()
            daos.studentDao.upsertStudents(listOf(Student("hal", "Hal"))).assertWritten()
            assertEquals(before + 1, awaitItem())
            dao.leaveAccount("uid-a").assertWritten()
            assertEquals(0, awaitItem())
        }
    }

    @Test
    fun a_second_sign_out_removal_does_not_remove_what_was_made_since() = syncedTest { dao ->
        dao.remove("uid-a", Int.MAX_VALUE).assertWritten()
        daos.seedClass("new", "10a", CaptureWorld.ana).assertWritten()
        val before = driver.dump()

        assertEquals(Some(SignedOutRemoval.Refused), dao.remove("uid-a", Int.MAX_VALUE))

        assertEquals(before, driver.dump())
    }

    @Test
    fun a_failure_at_any_write_of_a_sign_out_removal_changes_nothing() = syncedTest { dao ->
        val before = driver.dump()
        val writesNeeded = (0..200).firstOrNull { writes ->
            driver.writesLeft = writes
            val isRemoved = dao.remove("uid-a", Int.MAX_VALUE).isSome()
            driver.writesLeft = Int.MAX_VALUE
            if (!isRemoved) assertEquals(before, driver.dump(), "stopped after $writes writes")
            isRemoved
        }
        assertTrue(writesNeeded != null && writesNeeded > 20, "$writesNeeded")
    }

    @Test
    fun old_copies_go_after_a_sign_out_removal_also_if_that_takes_two_starts() = syncedTest { _ ->
        var isStuck = true
        var removals = 0
        val dao = daoOf(driver) { if (isStuck) None else Some(Unit).also { removals++ } }
        assertEquals(Some(Unit), dao.endSignOutRemoval())
        dao.remove("uid-a", Int.MAX_VALUE).assertWritten()

        assertEquals(None, dao.endSignOutRemoval())
        isStuck = false
        assertEquals(Some(Unit), daoOf(driver) { Some(Unit).also { removals++ } }.endSignOutRemoval())
        assertEquals(Some(Unit), dao.endSignOutRemoval())

        assertEquals(1, removals, "and then they are done with")
    }

    @Test
    fun old_copies_stay_without_a_committed_sign_out_removal() = syncedTest { _ ->
        var removals = 0
        val dao = daoOf(driver) { Some(Unit).also { removals++ } }
        driver.failOn = "DELETE FROM student"
        assertEquals(None, dao.remove("uid-a", Int.MAX_VALUE))
        driver.failOn = null
        dao.remove("uid-b", Int.MAX_VALUE).assertWritten()

        assertEquals(Some(Unit), dao.endSignOutRemoval())

        assertEquals(0, removals)
    }

    @Test
    fun the_overview_counts_rows_also_damaged_and_archived_ones() = runBlocking {
        SqlClassesDaosFactory.inMemoryDriver().use { driver ->
            DatabaseSchemaInitializer(driver).initSchema()
            val dao = daoOf(driver)
            assertEquals(Some(LocalDataOverview(0, 0, 0, 0, syncedUid = null)), dao.getOverview())

            listOf(
                "INSERT INTO rubric VALUES ('r', 'Half', NULL, 's', 'NO_SUCH_MODE', 0, 1, NULL)",
                "INSERT INTO school_class VALUES ('k1', '9b', 1, 1)",
                "INSERT INTO school_class VALUES ('k2', '9c', 0, 2)",
                "INSERT INTO student VALUES ('a', 'Ana', 1), ('b', 'Ben', 2), ('c', 'Cem', 3)",
                "INSERT INTO evaluation VALUES ('e1', 'r', 'T1', 'k1', 1), ('e2', 'r', 'T2', 'k1', 2), " +
                    "('e3', 'r', 'T3', 'k1', 3), ('e4', 'r', 'T4', 'k2', 4)",
                "UPDATE sync_state SET uid = 'uid-a'",
            ).forEach { driver.sql(it) }

            assertEquals(Some(LocalDataOverview(rubrics = 1, classes = 2, students = 3, evaluations = 4, "uid-a")), dao.getOverview())

            driver.sql("DROP TABLE descriptor")
            assertEquals(None, dao.removeAll("uid-a"))
            assertEquals("3", driver.value("SELECT COUNT(*) FROM student"))
        }
    }
}
