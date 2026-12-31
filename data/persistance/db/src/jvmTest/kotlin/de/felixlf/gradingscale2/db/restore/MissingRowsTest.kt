package de.felixlf.gradingscale2.db.restore

import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PullTestDevice
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.known
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.parked
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.waits
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowSamples.takeOver
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.SyncableStatus
import de.felixlf.gradingscale2.entities.sync.store.ParkReason
import kotlinx.serialization.json.JsonNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Rows that a restored account has not, not even as deleted. The script never leaves an account like that, so this is the net
 * below it, and the only place where a row goes because the server says nothing about it.
 */
class MissingRowsTest {
    private val facts = SyncRowSamples.criterionGrade
    private val ofBen = SyncItem.CriterionGrade("e1", "ben", "c1a", "l2", exactPercent = 0.1)
    private val style = SyncItem.CriterionGrade("e1", ADA, "c2", "l2")

    private val talk = key(SyncCollectionType.Rubrics, "r2")

    /** Another one of the class, so that a guard which looks at too much or too little is seen. */
    private val untouched = SyncItem.CriterionGrade("e3", ADA, "c1b", "l1", exactPercent = 0.9)

    private suspend fun PullTestDevice.isStored(key: RowKey) = row(key) in snapshot()

    private suspend fun PullTestDevice.assertAllIn() {
        assertEquals(emptyMap(), snapshot().filterKeys { it.startsWith("parked") })
        world.assertInSync()
    }

    /** [untouched] is there on both sides in each of these tests. */
    private fun missingTest(vararg missing: RowKey, block: suspend PullTestDevice.() -> Unit) = syncedTest {
        restore()
        forgetOnServer(missing.toList())
        block()
        assertTrue(isStored(untouched.key))
        assertTrue(isAliveOnServer(untouched.key))
    }

    @Test
    fun a_clean_row_goes_without_a_word_and_a_changed_one_stays_and_is_sent() =
        missingTest(facts.key, ofBen.key, style.key) {
            edit(version(ofBen, 1))

            assertRound()

            assertEquals(listOf(false, true, false), listOf(facts, ofBen, style).map { isStored(it.key) })
            assertTrue(isAliveOnServer(ofBen.key))
            assertFalse(known(facts.key) in snapshot())
            assertEquals(emptyList(), notices())
            assertAllIn()
        }

    /** The same as in an ordinary pull. */
    @Test
    fun a_clean_row_goes_with_what_is_below_it() = missingTest(*withChildren(key(SyncCollectionType.Evaluations, "e1")).toTypedArray()) {
        assertRound()
        withChildren(key(SyncCollectionType.Evaluations, "e1")).forEach { assertFalse(isStored(it), "$it") }
        assertAllIn()
    }

    @Test
    fun a_deletion_that_was_not_sent_has_nothing_left_to_delete() = missingTest(facts.key) {
        delete(facts.key, ofBen.key)
        assertRound()
        assertEquals(null, serverRow(facts.key))
        assertFalse(isAliveOnServer(ofBen.key), "the server has this one")
        assertAllIn()
    }

    /** Something here has written without a mark. Nobody can say that the server had this content. */
    @Test
    fun a_row_that_differs_without_an_entry_stays_and_is_sent() = missingTest(facts.key) {
        world.takeOver(listOf(version(facts, 7)))
        assertRound()
        assertEquals(ContentHash.of(version(facts, 7)), snapshot()[row(facts.key)])
        assertAllIn()
    }

    /** Not to be read is not the same as not there. Nobody can send it either, so it is only on this device then. */
    @Test
    fun a_damaged_row_stays() = missingTest(*withChildren(talk).toTypedArray()) {
        world.inStore { state.setCapture(false) }
        world.driver.sql("UPDATE criterion SET weight = 0.5 WHERE id = 'd1'")
        world.inStore { state.setCapture(true) }
        assertEquals("Damaged", snapshot()[row(talk)])

        round()

        assertTrue(isStored(talk))
        assertFalse(isAliveOnServer(talk))
        assertFalse(isStored(key(SyncCollectionType.Evaluations, "e2")), "a clean one below it")
    }

    /** A row that the server never confirmed and that nothing would ever send. */
    @Test
    fun a_row_that_nobody_knows_is_sent() = missingTest {
        val gil = SyncItem.Student("gil", "Gil", sortKey = 90)
        world.takeOver(listOf(gil))
        assertRound()
        assertTrue(isStored(gil.key))
        assertTrue(isAliveOnServer(gil.key))
        assertAllIn()
    }

    /** What the server has of it cannot be read yet, so nobody can say that this one is newer. */
    @Test
    fun a_row_that_nobody_knows_and_that_came_unreadable_is_not_marked() = syncedTest {
        val gil = SyncItem.Student("gil", "Gil", sortKey = 90)
        world.takeOver(listOf(gil))
        restore()
        account.put(gil, rev = 1)
        makeUnreadable(gil.key)

        assertRound()

        assertTrue(isStored(gil.key))
        assertEquals(emptyList(), world.driver.rows("SELECT * FROM syncable"))
    }

    /** It waited here before the restore, and the restored account does not have it: nothing is left to wait for. */
    @Test
    fun a_row_that_was_parked_before_goes_like_any_other() = missingTest {
        makeUnreadable(facts.key)
        assertRound()
        assertTrue(parked(facts.key) in snapshot())
        forgetOnServer(listOf(facts.key))
        account.setEpoch(3)

        assertRound()

        assertFalse(isStored(facts.key))
        assertAllIn()
    }

    /** Parked it would wait for ever: no server row will come and settle it. */
    @Test
    fun a_row_whose_deletion_is_refused_stays_and_is_sent() = missingTest(facts.key, style.key) {
        var refusals = 0
        world.driver.onWrite = { _, sql -> check(DELETE_GRADE !in sql || refusals++ > 0) { "disk full" } }
        assertRound()
        world.driver.onWrite = { _, _ -> }

        assertEquals(1, listOf(facts, style).count { isStored(it.key) })
        assertEquals(1, listOf(facts, style).count { isAliveOnServer(it.key) })
        assertAllIn()
    }

    @Test
    fun a_class_stays_for_an_evaluation_that_was_not_sent() {
        val club = key(SyncCollectionType.Classes, "k0")
        missingTest(club, key(SyncCollectionType.ClassMembers, "k0", "ben")) {
            edit(SyncItem.Evaluation("e9", "r1", "New", "k0", sortKey = 30))
            assertRound()
            assertTrue(isAliveOnServer(club))
            assertTrue(isAliveOnServer(key(SyncCollectionType.ClassMembers, "k0", "ben")))
            assertTrue(isAliveOnServer(key(SyncCollectionType.RosterRows, "e9", "ben")))
            assertAllIn()
        }
    }

    /** Only the evaluation tells that the rubric is needed: one that was not sent, or one that this app cannot read yet. */
    @Test
    fun a_rubric_stays_for_an_evaluation_that_is_not_sent_or_waits() = listOf(true, false).forEach { isParked ->
        syncedTest {
            val debate = SyncRowSamples.debate
            val exam = SyncItem.Evaluation("e9", "r9", "New", "k0", sortKey = 30)
            account.put(debate, rev = 3)
            assertRound()
            restore()
            if (isParked) {
                account.put(exam, rev = 1)
                makeUnreadable(exam.key)
            } else {
                edit(exam)
            }
            forgetOnServer(listOf(debate.key))

            assertRound()

            assertEquals(ContentHash.of(debate), snapshot()[row(debate.key)], "parked: $isParked")
            assertTrue(isAliveOnServer(debate.key), "parked: $isParked")
            assertTrue(isAliveOnServer(exam.key), "parked: $isParked")
            assertEquals(emptyList(), notices(), "parked: $isParked")
            if (!isParked) assertAllIn()
        }
    }

    @Test
    fun a_missing_rubric_without_an_evaluation_goes() = syncedTest {
        val debate = SyncRowSamples.debate
        account.put(debate, rev = 3)
        assertRound()
        restore()
        forgetOnServer(listOf(debate.key))
        assertRound()
        assertFalse(isStored(debate.key))
        assertEquals(emptyList(), notices())
        assertAllIn()
    }

    /** Nobody knows of a deletion, so nothing is marked. The evaluation waits for its rubric. */
    @Test
    fun the_rows_of_a_missing_pupil_wait_below_a_waiting_evaluation() = syncedTest {
        val ben = key(SyncCollectionType.Students, "ben")
        val exam = SyncItem.Evaluation("e9", "r9", "New", "k1", sortKey = 30)
        val rowsOfBen = listOf(
            SyncItem.RosterRow("e9", "ben", position = 0, leftClass = false),
            SyncItem.CriterionGrade("e9", "ben", "n2", "m1"),
        )
        restore()
        forgetOnServer(withChildren(ben))
        account.put(rowsOfBen + exam, rev = 1)

        repeat(2) { assertRound() }

        assertFalse(isStored(ben))
        (rowsOfBen + exam).forEach {
            assertEquals(waits(ParkReason.MISSING_PARENT, 1), snapshot()[parked(it.key)], "${it.key}")
            assertTrue(isAliveOnServer(it.key), "${it.key}")
        }
    }

    /** Rubric r2 takes its levels from the scale, and Ada's grade in it is one of them. */
    @Test
    fun a_missing_level_is_told_like_a_deleted_one() {
        val level = SyncRowSamples.grade.key
        val notices = listOf(true, false).map { isMissing ->
            var told = emptyList<String>()
            syncedTest {
                restore(deleted = if (isMissing) emptyList() else listOf(level))
                if (isMissing) forgetOnServer(listOf(level))
                assertRound()
                assertFalse(isStored(level))
                told = notices()
                assertAllIn()
            }
            told
        }
        assertEquals(listOf(listOf("levels rubrics~r2 (Talk): 1")), notices.distinct())
    }

    /** They come from before the database was copied, and somebody else decides about them (#117). */
    @Test
    fun a_row_with_an_entry_of_an_old_copy_is_not_deleted_but_sent() = missingTest(facts.key, ofBen.key, style.key) {
        mark(facts.key)
        edit(version(ofBen, 1))
        world.inStore { changes.setAsOldCopy() }

        assertRound()

        listOf(true, true, false).let { expected ->
            assertEquals(expected, listOf(facts, ofBen, style).map { isStored(it.key) })
            assertEquals(expected, listOf(facts, ofBen, style).map { isAliveOnServer(it.key) })
        }
        assertAllIn()
    }

    /** An account with an epoch and no rows was not restored by the script. What is here is all there is, so it goes up again. */
    @Test
    fun an_empty_account_with_a_higher_epoch_deletes_nothing() = syncedTest {
        edit(version(ofBen, 1))
        delete(style.key)
        account.server.write("users/${world.uid}/rows", JsonNull)
        account.setLastWrite(null)
        account.setEpoch(2)

        assertRound()

        (SyncRowSamples.all.map { it.key } - style.key).forEach {
            assertTrue(isStored(it), "$it")
            assertTrue(isAliveOnServer(it), "$it")
        }
        assertEquals(null, serverRow(style.key))
        assertEquals(emptyList(), notices())
        assertAllIn()
    }

    /** Its children wait for it, and nothing else would ever send it: the server refused it for the account of before. */
    @Test
    fun a_refused_change_is_tried_again_in_an_empty_account() = syncedTest {
        val club = SyncRowSamples.all.first { it.key == key(SyncCollectionType.Classes, "k1") }
        edit(version(club, 1))
        world.inStore { changes.settle(club.key, SyncableStatus.FAILED, "REFUSED") }
        account.server.write("users/${world.uid}/rows", JsonNull)
        account.setEpoch(2)

        assertRound()

        SyncRowSamples.all.forEach { assertTrue(isAliveOnServer(it.key), "${it.key}") }
        assertAllIn()
    }

    /** Only then: the server still has this row, and its answer to the change would be the same. */
    @Test
    fun a_refused_change_of_a_row_that_came_again_stays_refused() = missingTest(facts.key) {
        edit(version(ofBen, 1))
        world.inStore { changes.settle(ofBen.key, SyncableStatus.FAILED, "REFUSED") }

        round()

        assertEquals(SyncableStatus.FAILED, world.inStore { changes.unsent(ofBen.key) })
    }

    private companion object {
        const val DELETE_GRADE = "DELETE FROM criterion_grade WHERE evaluation_id = ? AND student_id = ? AND criterion_id = ?"
    }
}
