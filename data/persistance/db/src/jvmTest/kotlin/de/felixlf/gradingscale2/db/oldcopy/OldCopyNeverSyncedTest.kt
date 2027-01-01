package de.felixlf.gradingscale2.db.oldcopy

import de.felixlf.gradingscale2.db.AcceptedTerms.emptyAccount
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.deleteAccount
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.serverRevs
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PULL
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PUSH
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.sync.RoundResult
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A copy (#117) of a device that had an owner but had not synced yet. If the account has no epoch either, no page ever comes that
 * would end the download, and yet everything here has to be sent.
 */
class OldCopyNeverSyncedTest {
    private fun copyTest(block: suspend SyncWorld.(CopyRounds) -> Unit) = runBlocking {
        SyncWorld.open(FakeSyncServer(), deviceId = "phone").use { phone ->
            phone.saveStudent("ana", "Ana")
            phone.saveStudent("ben", "Ben")
            phone.copiedTo("tablet", isMarkerCopied = false).use { tablet ->
                val rounds = CopyRounds(tablet)
                rounds.findOut()
                tablet.block(rounds)
            }
        }
    }

    private suspend fun SyncWorld.hasEnded() = inStore { state.read() }.resync == null

    @Test
    fun an_account_without_an_epoch_gets_everything_in_the_same_round() = copyTest { rounds ->
        assertEquals(RoundResult.Done, rounds.run())
        assertTrue(hasEnded())
        assertEquals(1L, inStore { state.read() }.epoch)
        assertEquals(mapOf("students~ana" to 1L, "students~ben" to 1L), serverRevs())
        assertInSync()
    }

    @Test
    fun a_stop_at_any_write_ends_the_same() {
        val steps = generateSequence(0) { it + 1 }.takeWhile { step ->
            var wasStopped = false
            copyTest { rounds ->
                driver.writesLeft = step
                wasStopped = rounds.run() != RoundResult.Done
                driver.writesLeft = Int.MAX_VALUE
                rounds.sync("$step")
                assertTrue(hasEnded(), "$step")
                assertEquals(mapOf("students~ana" to 1L, "students~ben" to 1L), serverRevs(), "$step")
                assertInSync("$step")
            }
            wasStopped
        }.count()
        assertTrue(steps > 5, "$steps")
    }

    @Test
    fun a_stop_around_any_request_ends_the_same() = (0..12).forEach { step ->
        copyTest { rounds ->
            var passed = 0
            val stopHere: suspend (String) -> Unit = { if (passed++ == step) error("stopped") }
            rounds.before = stopHere
            rounds.after = stopHere
            try {
                rounds.run()
            } catch (_: IllegalStateException) {
                // The app is gone
            }
            rounds.before = {}
            rounds.after = {}
            rounds.sync("$step")
            assertInSync("$step")
        }
    }

    /** Then it is a first download, as for any new device. */
    @Test
    fun an_account_that_has_data_meanwhile_is_downloaded_first() = copyTest { rounds ->
        SyncWorld.open(server, deviceId = "laptop").use { laptop ->
            laptop.saveStudent("ana", "Laptop")
            CopyRounds(laptop).sync()
        }
        val requests = mutableListOf<String>()
        rounds.before = { requests += it }

        assertEquals(RoundResult.Done, rounds.run())

        assertTrue(requests.indexOf(PULL) in 0..<requests.indexOf(PUSH))
        assertEquals(listOf("Laptop", "Ben"), driver.rows("SELECT name FROM student ORDER BY id").map { it["name"] })
        assertInSync()
    }

    /** It has no epoch either, and what is here must not bring it back. */
    @Test
    fun a_deleted_account_stays_deleted() = copyTest { rounds ->
        deleteAccount()
        val before = driver.dump()
        assertEquals(RoundResult.Paused(SyncPause.ACCOUNT_DELETED), rounds.run())
        assertEquals(before, driver.dump())
        assertEquals(emptyMap(), serverRevs())
    }

    /** Emptied without a sign of a deletion. A device that knew an epoch must not take it for a new account. */
    @Test
    fun a_copy_that_knew_an_epoch_creates_none() = runBlocking<Unit> {
        SyncWorld.open(FakeSyncServer(), deviceId = "phone").use { phone ->
            phone.saveStudent("ana", "Ana")
            CopyRounds(phone).sync()
            phone.saveStudent("ben", "Ben")
            phone.copiedTo("tablet", isMarkerCopied = false).use { tablet ->
                val rounds = CopyRounds(tablet)
                rounds.findOut()
                tablet.server.emptyAccount()
                val before = tablet.driver.dump()

                assertEquals(RoundResult.FullResyncNeeded, rounds.run())

                assertEquals(before, tablet.driver.dump())
                assertNull(tablet.server.read("users/uid-1/meta/epoch").takeIf { it != JsonNull })
                assertNotNull(tablet.inStore { state.read() }.resync)
            }
        }
    }
}
