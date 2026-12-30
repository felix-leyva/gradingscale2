package de.felixlf.gradingscale2.db

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.models.rubric.CriterionGrade
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.NewOwner
import de.felixlf.gradingscale2.entities.sync.store.SqlSyncFeed
import de.felixlf.gradingscale2.entities.sync.store.SyncOwner
import de.felixlf.gradingscale2.entities.sync.store.SyncTransaction
import de.felixlf.gradingscale2.oldapp.OldAppImportMarker
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The parts of a take-over (#116) on real tables and triggers; their order as a whole is the engine's. */
class SqlLocalDataTest {
    private val newOwner = NewOwner("uid-b", "b@school.test", "device-b", "installation-b")
    private val builtIn = persistentListOf(CaptureWorld.scaleB, CaptureWorld.scaleA)

    /** A signed-in device where every table holds something, with nothing to send. */
    private fun filledTest(block: suspend SyncWorld.() -> Unit) = syncTest {
        listOf(CaptureWorld.scaleB, CaptureWorld.scaleA).forEach { scaleDao.upsertGradeScale(it).assertWritten() }
        listOf(CaptureWorld.rubric2, CaptureWorld.rubric1).forEach { daos.rubricDao.upsertRubric(it).assertWritten() }
        daos.seedClass("k2", "9c", CaptureWorld.dana).assertWritten()
        daos.seedClass("k1", "9b", CaptureWorld.ben, CaptureWorld.ana).assertWritten()
        daos.evaluationDao.upsertEvaluation(CaptureWorld.evaluation1).assertWritten()
        daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "ben", "c2", "l1")).assertWritten()
        daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "ana", "c1b", "l2")).assertWritten()
        daos.gradeDao.upsertCriterionGrade(CriterionGrade("e1", "ana", "c1a", "l1", 0.7)).assertWritten()
        listOf(
            "INSERT INTO weighted_grade VALUES ('w1', 0.5, 1.0)",
            "INSERT INTO built_in_scales_created VALUES (1)",
            "INSERT INTO share_origin VALUES ('share-1', 'DE', 'Köln', 5)",
            "INSERT INTO hidden_share VALUES ('share-2', 'rubrics', 'Oral exam', 6)",
            "INSERT INTO blocked_sharer VALUES ('code-1', 'R. Klein', 'Oral exam', 7)",
            "INSERT INTO sync_batch (id, seq, body) VALUES ('b1', 4, 'Ana')",
            "INSERT INTO sync_row (collection, k1, rev, body) VALUES ('classes', 'k1', 7, 'Ana')",
            "INSERT INTO sync_parked VALUES ('students~x', 3, 'Ana', 'REFUSED', '1')",
            "INSERT INTO sync_notice VALUES (3, 'DELETED_ELSEWHERE', 'students~x', 'Ana', 'd2', 0, 1)",
            "INSERT INTO sync_device VALUES ('d2', 'Pixel 8', 'phone', 5)",
            "UPDATE sync_state SET next_seq = 5, epoch = 2, cursor = 9, account_email = 'a@school.test', first_sync_done = 1, " +
                "installation_id = 'i', resync = 'OTHER_EPOCH', resync_epoch = 2",
            "DELETE FROM syncable",
        ).forEach { driver.sql(it) }
        assertEquals(setOf("syncable"), driver.dump().filterValues { it.isEmpty() }.keys, "a table is not seeded")
        block()
    }

    private suspend fun SyncWorld.setAside(cell: String) =
        driver.sql("INSERT INTO sync_parked VALUES ('lost:criterionGrades~$cell', 0, 'Ana', 'LOST_CRITERION', '')")

    private suspend fun SyncWorld.assertRefused(block: suspend SyncTransaction.() -> Unit) {
        val before = driver.dump()
        assertEquals(None, store.transaction(block))
        assertEquals(before, driver.dump())
    }

    /** From the tables and [SyncedTable], in the order of the keys. */
    private suspend fun SyncWorld.storedKeys(): Map<SyncCollectionType, List<RowKey>> = SyncedTable.entries
        .flatMap { synced -> driver.rows("SELECT * FROM ${synced.table}").map(synced::keyOf) }
        .distinct()
        .sortedBy { it.components.joinToString("~") }
        .groupBy { it.collection }

    @Test
    fun the_keys_of_a_collection_are_all_its_rows_in_the_order_of_their_ids() = filledTest {
        val expected = storedKeys()
        assertEquals(SyncCollectionType.entries.toSet(), expected.keys)
        SyncCollectionType.entries.forEach { type ->
            assertEquals<List<RowKey>>(expected.getValue(type), inStore { localData.keys(type) }, type.wireName)
        }
    }

    @Test
    fun damaged_rows_have_keys_and_get_marks() = syncTest {
        driver.sql("UPDATE sync_state SET capture = 0")
        driver.sql("INSERT INTO rubric (id, name, grade_scale_id, level_mode_type) VALUES ('r', 'Half', 's', 'NO_SUCH_MODE')")
        driver.sql("UPDATE sync_state SET capture = 1")
        val rubric = RowKey(SyncCollectionType.Rubrics, persistentListOf("r"))
        inStore {
            assertEquals(listOf(rubric), localData.keys(SyncCollectionType.Rubrics))
            assertEquals(emptyList(), localData.keys(SyncCollectionType.GradeScales))
            localData.markAll()
            assertEquals(listOf(rubric), changes.pending())
        }
    }

    @Test
    fun every_stored_row_is_marked_once_and_parents_first() = filledTest {
        inStore {
            localData.markAll()
            localData.markAll()
        }
        val pending = inStore { changes.pending() }
        assertEquals(storedKeys().values.flatten().toSet(), pending.toSet())
        assertEquals(pending.distinct(), pending)
        assertEquals(pending.sortedBy { it.collection }, pending)
    }

    /** A row that is on its way keeps its entry, and a refused one gets another chance. */
    @Test
    fun marking_all_leaves_frozen_entries_alone_and_replaces_refused_ones() = filledTest {
        insertEntry("ana", SyncableStatus.SENDING)
        insertEntry("ben", SyncableStatus.FAILED)
        inStore { localData.markAll() }
        assertEquals(
            listOf("ana PENDING", "ana SENDING", "ben PENDING", "dana PENDING"),
            driver.rows("SELECT k1, status FROM syncable WHERE collection = 'students' ORDER BY k1, status")
                .map { "${it["k1"]} ${it["status"]}" },
        )
    }

    @Test
    fun marks_are_not_lost_silently_while_capture_is_off() = filledTest {
        assertRefused {
            state.setCapture(false)
            localData.markAll()
        }
    }

    private suspend fun SyncWorld.insertEntry(studentId: String, status: SyncableStatus) =
        driver.sql("INSERT INTO syncable (collection, k1, status, created_at) VALUES ('students', '$studentId', '${status.name}', 0)")

    @Test
    fun a_change_counts_as_unsent_until_the_server_is_known_to_have_it() = SyncableStatus.entries.forEach { status ->
        syncTest {
            assertEquals(0, inStore { localData.unsentChanges() })
            insertEntry("ana", status)
            val isUnsent = status != SyncableStatus.CONFIRMED && status != SyncableStatus.DISCARDED
            assertEquals(if (isUnsent) 1 else 0, inStore { localData.unsentChanges() }, status.name)
        }
    }

    @Test
    fun a_row_that_was_edited_after_the_copy_was_found_counts_once() = syncTest {
        insertEntry("ana", SyncableStatus.OLD_COPY)
        insertEntry("ana", SyncableStatus.PENDING)
        insertEntry("ben", SyncableStatus.OLD_COPY)
        assertEquals(2, inStore { localData.unsentChanges() })
    }

    @Test
    fun a_row_that_was_edited_while_it_is_sent_counts_once() = syncTest {
        insertEntry("ana", SyncableStatus.UNKNOWN)
        insertEntry("ana", SyncableStatus.PENDING)
        insertEntry("ben", SyncableStatus.PENDING)
        listOf("'e1', 'ana', 'c1'", "'e1', 'ana', 'c2'", "'e1', 'ben', 'c1'", "'e2', 'ana', 'c1'").forEach {
            driver.sql("INSERT INTO syncable (collection, k1, k2, k3, status, created_at) VALUES ('criterionGrades', $it, 'PENDING', 0)")
        }
        assertEquals(6, inStore { localData.unsentChanges() })
    }

    /** Only this device has them, so a removal would lose them. */
    @Test
    fun grades_that_were_set_aside_are_unsent_and_parked_server_rows_are_not() = syncTest {
        driver.sql("INSERT INTO sync_parked VALUES ('students~x', 3, 'Ana', 'REFUSED', '1')")
        assertEquals(0, inStore { localData.unsentChanges() })
        setAside("e1~ana~x")
        setAside("e1~ben~x")
        assertEquals(2, inStore { localData.unsentChanges() })
        insertEntry("ana", SyncableStatus.FAILED)
        assertEquals(3, inStore { localData.unsentChanges() })
    }

    @Test
    fun a_forgotten_account_leaves_the_data_and_the_grades_that_were_set_aside() = filledTest {
        setAside("e1~ana~x")
        insertEntry("ana", SyncableStatus.PENDING)
        insertEntry("ben", SyncableStatus.OLD_COPY)
        val before = driver.dump()

        inStore { localData.forgetAccount() }

        val after = driver.dump()
        val changed = before.keys.filter { before[it] != after[it] }.toSet()
        assertEquals(setOf("syncable", "sync_batch", "sync_row", "sync_parked", "sync_state", "sync_notice", "sync_device"), changed)
        assertEquals(setOf("sync_state", "sync_parked"), changed.filter { after.getValue(it).isNotEmpty() }.toSet())
        assertEquals(listOf("lost:criterionGrades~e1~ana~x"), after.getValue("sync_parked").map { it["row_key"] })
        assertEquals(newInstallState(), driver.rows("SELECT * FROM sync_state"), "the address goes too")
    }

    private suspend fun newInstallState(): List<Map<String, String?>> = SqlClassesDaosFactory.inMemoryDriver().let { driver ->
        SqlClassesDaosFactory.create(driver).use { driver.rows("SELECT * FROM sync_state") }
    }

    @Test
    fun a_removal_takes_everything_but_the_calculator_on_request() = listOf(true, false).forEach { keepsCalculator ->
        filledTest {
            setAside("e1~ana~x")
            inStore {
                localData.forgetAccount()
                localData.removeAll(keepsCalculator)
            }
            val left = driver.dump().filterValues { it.isNotEmpty() }.keys
            val kept = setOf("sync_state", "hidden_share", "blocked_sharer")
            assertEquals(if (keepsCalculator) kept + "weighted_grade" else kept, left)
        }
    }

    /** Or the old app's data, which was never imported, would be imported into the next account. */
    @Test
    fun a_removal_ends_the_import_of_the_old_app_and_a_removal_that_is_undone_does_not() = filledTest {
        val marker = OldAppImportMarker(driver)
        assertRefused {
            localData.forgetAccount()
            localData.removeAll(keepsCalculator = true)
            error("late")
        }
        assertFalse(marker.isSet())

        inStore {
            localData.forgetAccount()
            localData.removeAll(keepsCalculator = true)
        }
        assertTrue(marker.isSet())
    }

    @Test
    fun a_stored_rubric_names_its_scale_and_the_criteria_that_grades_are_on() = filledTest {
        val stored = inStore { localData.storedRubrics() }
        assertEquals(
            listOf(CaptureWorld.rubric1, CaptureWorld.rubric2).map { rubric ->
                Triple(rubric.id, rubric.gradeScaleId, rubric.leafCriterionIds.toSet())
            },
            stored.map { Triple(it.id, it.gradeScaleId, it.leafCriterionIds.toSet()) },
        )
    }

    /** A rubric that cannot be read has no model, but its scale and criteria still decide what a combination keeps. */
    @Test
    fun a_damaged_rubric_is_stored_too() = syncTest {
        driver.sql("INSERT INTO rubric (id, name, grade_scale_id, level_mode_type) VALUES ('r', 'Half', 's', 'NO_SUCH_MODE')")
        driver.sql("INSERT INTO criterion (id, rubric_id, position, name, weight) VALUES ('group', 'r', 0, 'G', 1.0)")
        driver.sql(
            "INSERT INTO criterion (id, rubric_id, parent_id, position, name, weight) " +
                "VALUES ('leaf', 'r', 'group', 0, 'L', 1.0)",
        )
        val stored = inStore { localData.storedRubrics() }.single()
        assertEquals(Triple("r", "s", setOf("leaf")), Triple(stored.id, stored.gradeScaleId, stored.leafCriterionIds.toSet()))
    }

    /** Each deleted row would be a tombstone for the account. */
    @Test
    fun data_with_an_owner_or_with_capture_on_is_not_removed() = filledTest {
        assertRefused { localData.removeAll(keepsCalculator = false) }
        assertRefused {
            state.setCapture(false)
            localData.removeAll(keepsCalculator = true)
        }
        assertRefused {
            localData.forgetAccount()
            state.setCapture(true)
            localData.removeAll(keepsCalculator = false)
        }
    }

    @Test
    fun built_in_scales_are_created_like_on_a_new_installation_but_only_once() = syncTest {
        driver.sql("UPDATE sync_state SET capture = 0")
        inStore { localData.createBuiltInScales(builtIn) }
        val created = driver.dump()
        assertEquals(Some(true), scaleDao.areBuiltInGradeScalesCreated())
        SqlClassesDaosFactory.inMemoryDriver().let { driver ->
            SyncWorld.open(driver = driver).use { installed ->
                driver.sql("UPDATE sync_state SET capture = 0")
                installed.scaleDao.createBuiltInGradeScales(builtIn).assertWritten()
                assertEquals(driver.dump(), created)
            }
        }

        builtIn.forEach { scaleDao.deleteGradeScale(it.id).assertWritten() }
        inStore { localData.createBuiltInScales(builtIn) }
        assertEquals("0", driver.value("SELECT COUNT(*) FROM grade_scale"), "the teacher deleted them")
    }

    @Test
    fun a_failure_after_the_built_in_scales_takes_them_back() = syncTest {
        assertRefused {
            localData.createBuiltInScales(builtIn)
            error("late")
        }
        assertEquals(Some(false), scaleDao.areBuiltInGradeScalesCreated())
    }

    @Test
    fun an_account_that_says_which_scales_there_are_gets_no_built_in_ones() = syncTest {
        repeat(2) { inStore { localData.setBuiltInScalesCreated() } }
        scaleDao.createBuiltInGradeScales(builtIn).assertWritten()
        inStore { localData.createBuiltInScales(builtIn) }
        assertEquals("0", driver.value("SELECT COUNT(*) FROM grade_scale"))
    }

    /** What the engine does when the teacher replaces the data: all at once, and the feed tells the worker. */
    private suspend fun SyncWorld.replaceOwner() = store.transaction {
        localData.forgetAccount()
        localData.removeAll(keepsCalculator = true)
        localData.createBuiltInScales(builtIn)
        state.adopt(newOwner)
        localData.markAll()
    }

    @Test
    fun a_replaced_owner_wakes_the_worker_with_the_new_rows() = filledTest {
        replaceOwner().assertWritten()

        val feed = SqlSyncFeed(Database(driver).syncFeedQueries, SqlTestDispatchers)
        assertEquals(SyncOwner("uid-b", "device-b"), feed.owner().first())
        assertEquals(6, feed.queue().first().waiting, "two scales with four grades and no tombstone")
        daos.studentDao.upsertStudents(listOf(Student("gus", "Gus"))).assertWritten()
        assertEquals(7, feed.queue().first().waiting, "capture is on")
    }

    @Test
    fun a_stop_at_any_write_changes_nothing() = filledTest {
        val before = driver.dump()
        val writesNeeded = (0..200).firstOrNull { writes ->
            driver.writesLeft = writes
            val isReplaced = replaceOwner().isSome()
            driver.writesLeft = Int.MAX_VALUE
            if (!isReplaced) assertEquals(before, driver.dump(), "stopped after $writes writes")
            isReplaced
        }
        assertTrue(writesNeeded != null && writesNeeded > 25, "$writesNeeded")
        assertNotEquals(before, driver.dump())
    }
}
