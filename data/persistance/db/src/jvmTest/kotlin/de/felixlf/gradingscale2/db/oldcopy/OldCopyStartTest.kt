package de.felixlf.gradingscale2.db.oldcopy

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OneDispatcher
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.SetupDevice
import de.felixlf.gradingscale2.db.SetupDevice.Companion.setupTest
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.sync.store.ResyncReason
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.time.Duration.Companion.minutes

/** What the start of the real app does with the installation id (#117), with the real sync service and first sign-in. */
@OptIn(ExperimentalCoroutinesApi::class)
class OldCopyStartTest {
    /** [SetupDevice] with the data of a phone that is in sync but for Ana, whose name the laptop has changed since. */
    private fun copyTest(
        isMarkerCopied: Boolean,
        phoneGoesOn: Boolean = false,
        block: suspend SetupDevice.() -> Unit,
    ) = runTest {
        val dispatchers = OneDispatcher(StandardTestDispatcher(testScheduler))
        val server = FakeSyncServer()
        SyncWorld.open(server, deviceId = "phone", dispatcherProvider = dispatchers).use { phone ->
            listOf("ana", "ben").forEach { phone.saveStudent(it, "Start") }
            CopyRounds(phone).sync()
            phone.saveStudent("ana", "Old")
            phone.copiedTo("tablet", isMarkerCopied, dispatchers).use { tablet ->
                if (phoneGoesOn) CopyRounds(phone).sync()
                SyncWorld.open(server, deviceId = "laptop", dispatcherProvider = dispatchers).use { laptop ->
                    CopyRounds(laptop).sync()
                    laptop.saveStudent("ana", "Laptop")
                    CopyRounds(laptop).sync()
                }
                SetupDevice(tablet, dispatchers, this).apply {
                    block()
                    killApp()
                }
            }
        }
    }

    private suspend fun SyncWorld.names(): List<String?> = driver.rows("SELECT name FROM student ORDER BY id").map { it["name"] }

    @Test
    fun a_copy_is_a_new_device_that_syncs_by_itself() = copyTest(isMarkerCopied = false) {
        openApp()
        pass(2.minutes)
        assertEquals("tablet-1", deviceId())
        assertEquals(listOf<String?>("Laptop", "Start"), world.names())
        assertInSync("uid-1")
    }

    /** The start finds nothing, the first round does. The service goes on with the new id by itself. */
    @Test
    fun a_copy_with_the_same_marker_becomes_a_new_device_while_it_runs() = copyTest(isMarkerCopied = true, phoneGoesOn = true) {
        openApp()
        pass(2.minutes)
        assertEquals("tablet-1", deviceId())
        assertEquals(listOf<String?>("Laptop", "Start"), world.names())
        assertInSync("uid-1")
    }

    /** The folder arrives signed out, and what is edited before the sign-in is of today. */
    @Test
    fun an_edit_before_the_sign_in_counts_as_new() = copyTest(isMarkerCopied = false) {
        accounts.signOut()
        openApp()
        assertEquals(ResyncReason.OLD_COPY, world.inStore { state.read() }.resync?.reason)
        assertEquals(emptyList(), requests)
        world.saveStudent("ana", "Today")
        accounts.signInAs("uid-1")
        pass(2.minutes)
        assertEquals(listOf<String?>("Today", "Start"), world.names())
        assertInSync("uid-1")
    }

    @Test
    fun an_unreadable_marker_lets_nothing_out_and_changes_nothing() = copyTest(isMarkerCopied = false) {
        val installation = world.installation
        world.installation = None
        val before = dump()
        openApp()
        pass(3.minutes)
        assertEquals(before, dump())
        assertEquals(emptyList(), requests)

        world.installation = installation
        pass(10.minutes)
        assertEquals(listOf<String?>("Laptop", "Start"), world.names())
        assertInSync("uid-1")
    }

    @Test
    fun the_data_of_this_installation_keeps_its_device_id() = copyTest(isMarkerCopied = true) {
        openApp()
        pass(2.minutes)
        assertEquals("phone", deviceId())
        assertEquals(listOf<String?>("Old", "Start"), world.names(), "an unsent change of today, as far as anybody can tell")
        assertInSync("uid-1")
    }

    /** With an id that is not stored, the next start would take the data for a copy. */
    @Test
    fun without_a_marker_nobody_becomes_the_owner() = setupTest {
        world.saveStudent("ana", "Ana")
        val installation = world.installation
        world.installation = None
        val before = dump()
        openApp()
        assertEquals(SyncSetupState.NotNow(SetupObstacle.TryLater), state)
        assertEquals(before, dump())

        world.installation = installation
        setup.retry()
        settle()
        assertEquals("uid-1", ownerUid())
        assertEquals(installation, Some(world.inStore { state.read() }.installationId!!))
        val device = deviceId()
        killApp()
        openApp()
        pass(1.minutes)
        assertEquals(device, deviceId(), "no copy")
        assertNotEquals(null, device)
        assertInSync("uid-1")
    }
}
