package de.felixlf.gradingscale2.db.restore

import de.felixlf.gradingscale2.db.AcceptedTerms
import de.felixlf.gradingscale2.db.AcceptedTerms.emptyAccount
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PullTestDevice
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.row
import de.felixlf.gradingscale2.db.PullTestDevice.Companion.syncedTest
import de.felixlf.gradingscale2.db.PullTransport
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.saveStudents
import de.felixlf.gradingscale2.db.PushSupport.studentIds
import de.felixlf.gradingscale2.db.SyncRowSamples
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.entities.sync.store.ResyncReason
import de.felixlf.gradingscale2.sync.RoundResult
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The account changes again, breaks off or is big while a device downloads it completely (#117). */
class RestoredDownloadTest {
    private val exam = SyncRowSamples.evaluation
    private val scale = SyncRowSamples.scale
    private val facts = SyncRowSamples.criterionGrade

    private suspend fun PullTestDevice.assertStored(vararg items: SyncItem) {
        val rows = snapshot()
        items.forEach { assertEquals(ContentHash.of(it), rows[row(it.key)], "${it.key}") }
    }

    /** F7: an emptied account must not be filled as a new one while the download is running, or ever. */
    @Test
    fun an_account_emptied_during_the_download_is_not_taken_for_a_new_one() = (1..3).forEach { page ->
        syncedTest {
            edit(version(exam, 1))
            restore()
            val transport = PullTransport(world.transport, limit = 10)
            transport.onPageAnswered = { if (it == page) account.server.emptyAccount(world.uid) }

            assertEquals(RoundResult.FullResyncNeeded, round(transport), "page $page")

            val stored = world.driver.dump()
            assertEquals(null to ResyncReason.OTHER_EPOCH.name, epochAndResync(), "page $page")
            assertEquals(RoundResult.FullResyncNeeded, round(), "page $page")
            assertEquals(stored, world.driver.dump(), "page $page")
            assertEquals(AcceptedTerms.emptied, account.server.read("users/${world.uid}"), "page $page")
            assertStored(version(exam, 1), SyncRowSamples.student)
        }
    }

    /**
     * The rows of the first download are not those of the second one: what only the first one had goes, and the mix of both
     * decides nothing.
     */
    @Test
    fun an_epoch_that_rises_between_two_pages_starts_the_download_again() = (1..4).forEach { page ->
        syncedTest {
            restore(changed = listOf(version(scale, 5)))
            val transport = PullTransport(world.transport, limit = 8)
            transport.onPageAnswered = {
                if (it == page) restore(changed = listOf(version(scale, 9)), deleted = listOf(facts.key), epoch = 3)
            }

            assertEquals(RoundResult.Done, round(transport), "page $page")

            assertEquals(3L to null, epochAndResync(), "page $page")
            assertStored(version(scale, 9), exam)
            assertFalse(row(facts.key) in snapshot(), "page $page")
            world.assertInSync("page $page")
        }
    }

    /** The second look is the last one: whoever raises the epoch again and again does not keep the round going. */
    @Test
    fun a_round_starts_again_only_once() = syncedTest {
        var epoch = 2L
        restore()
        val transport = PullTransport(world.transport, limit = 8)
        transport.onPageAnswered = { account.setEpoch(++epoch) }

        assertEquals(RoundResult.FullResyncNeeded, round(transport))

        val pullsFromTheStart = transport.pulls.count { it.since == 0L }
        assertEquals(2, pullsFromTheStart)
        assertRound()
        world.assertInSync()
    }

    /** With the real page size and the biggest part of the script, whose rows share one time. */
    @Test
    fun a_big_account_comes_in_several_pages() = runBlocking {
        SyncWorld.open().use { phone ->
            phone.saveStudents(studentIds(2_600))
            assertEquals(RoundResult.Done, phone.roundWith())
            val restore = AccountRestore(FakeAccountAdmin(phone.server), phone.uid)
            val backup = restore.backup()
            phone.saveStudents(studentIds(2_700).takeLast(100))
            assertEquals(RoundResult.Done, phone.roundWith())
            phone.saveStudent("s7", "Unsent")
            restore.run(backup)
            val transport = PullTransport(phone.transport)

            assertEquals(RoundResult.Done, phone.roundWith(transport))

            assertTrue(transport.pulls.size > 1, "one page only")
            assertEquals(2_600, phone.driver.rows("SELECT id FROM student").size)
            assertEquals("Unsent", phone.driver.rows("SELECT name FROM student WHERE id = 's7'").single()["name"])
            phone.assertInSync()
        }
    }

    /** What is said about another epoch today, said once more because the round now acts on it. */
    @Test
    fun a_lower_epoch_or_none_changes_and_sends_nothing() = listOf(JsonNull, JsonPrimitive(0)).forEach { epoch ->
        syncedTest {
            edit(version(exam, 1))
            delete(facts.key)
            restore()
            account.server.write("users/${world.uid}/meta/epoch", epoch)
            val before = world.driver.dump()
            val server = account.server.read("users/${world.uid}")

            repeat(2) { assertEquals(RoundResult.FullResyncNeeded, round(), "$epoch") }

            assertEquals(before, world.driver.dump(), "$epoch")
            assertEquals(server, account.server.read("users/${world.uid}"), "$epoch")
        }
    }

    /** The last send of a hidden app has no time for a download. */
    @Test
    fun the_last_send_neither_begins_nor_continues_the_download() = syncedTest {
        edit(version(exam, 1))
        restore()
        val before = world.driver.dump()
        assertEquals(RoundResult.FullResyncNeeded, world.newRound().sendOnly())
        assertEquals(before, world.driver.dump())

        val transport = PullTransport(world.transport, limit = 8)
        transport.onPageAnswered = { if (it == 2) world.network.setOnline(false) }
        assertEquals(RoundResult.Unreachable, round(transport))
        world.network.setOnline(true)
        val inTheMiddle = world.driver.dump()
        assertEquals(RoundResult.FullResyncNeeded, world.newRound().sendOnly())
        assertEquals(inTheMiddle, world.driver.dump())

        assertRound()
        world.assertInSync()
    }
}
