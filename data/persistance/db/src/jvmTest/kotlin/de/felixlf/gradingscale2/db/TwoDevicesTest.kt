package de.felixlf.gradingscale2.db

import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.SyncRowSamples.ADA
import de.felixlf.gradingscale2.db.SyncRowSamples.key
import de.felixlf.gradingscale2.db.SyncRowVariants.version
import de.felixlf.gradingscale2.entities.sync.ContentHash
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncItem
import de.felixlf.gradingscale2.sync.PushResult
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Two devices of one teacher on one server with its rules, each of which edits while it is offline. */
class TwoDevicesTest {
    private suspend fun PullTestDevice.sync() {
        assertTrue(pull().isRight())
        assertEquals(PushResult.Done, world.worker().push())
    }

    /** All entity tables, without the internal row numbers. */
    private suspend fun PullTestDevice.content(): Map<String, Set<Map<String, String?>>> {
        val tables = world.driver.dump()
        return SyncedTable.entries.associate { synced ->
            synced.table to tables.getValue(synced.table).map { it - "stored_rowid" }.toSet()
        }
    }

    private fun twoDevices(block: suspend (phone: PullTestDevice, laptop: PullTestDevice) -> Unit) = runBlocking {
        val server = FakeSyncServer()
        // Only its clock is used: the devices write through the rules.
        val account = ServerAccount(server).apply { setEpoch(null) }
        SyncWorld.open(server, deviceId = "phone").use { phone ->
            SyncWorld.open(server, deviceId = "laptop").use { laptop ->
                val devices = listOf(PullTestDevice(phone, account), PullTestDevice(laptop, account))
                devices.first().edit(*SyncRowSamples.all.toTypedArray())
                devices.forEach { it.sync() }
                assertEquals(devices.first().content(), devices.last().content())
                block(devices.first(), devices.last())
                devices.forEach { it.sync() }
                devices.forEach { it.sync() }
                assertEquals(devices.first().content(), devices.last().content())
                devices.forEach { device ->
                    assertEquals(emptyList(), device.world.inStore { changes.pending() })
                    assertEquals(emptyList(), device.world.inStore { parkedRows.all() })
                    assertEquals(0, device.world.daos.foreignKeyViolations())
                }
            }
        }
    }

    /** The example of §7.1: the later sync wins, and both show the same. */
    @Test
    fun the_same_grade_on_two_devices_ends_equal() = twoDevices { phone, laptop ->
        phone.edit(version(SyncRowSamples.criterionGrade, 3))
        laptop.edit(version(SyncRowSamples.criterionGrade, 2))
        laptop.sync()
        phone.sync()
        laptop.sync()
        val expected = PullTestDevice.row(SyncRowSamples.criterionGrade.key) to
            ContentHash.of(version(SyncRowSamples.criterionGrade, 3))
        listOf(phone, laptop).forEach { assertEquals(expected.second, it.snapshot()[expected.first]) }
    }

    @Test
    fun other_edits_and_deletions_on_both_ends_equal() = twoDevices { phone, laptop ->
        phone.edit(version(SyncRowSamples.rubric, 1), version(SyncRowSamples.student, 1), SyncItem.Student("new", "New", sortKey = 50))
        phone.edit(SyncItem.ClassMember("k2", "new", position = 4))
        phone.delete(key(SyncCollectionType.Grades, "g0a"))
        laptop.edit(version(SyncRowSamples.schoolClass, 1), version(SyncRowSamples.rosterRow, 1))
        laptop.delete(key(SyncCollectionType.Evaluations, "e2"), key(SyncCollectionType.Classes, "k0"))
    }

    /** Graded offline on the phone, deleted on the laptop: delete wins, and the phone keeps the notice. */
    @Test
    fun a_grade_for_a_student_who_was_deleted_elsewhere_is_discarded() = twoDevices { phone, laptop ->
        laptop.delete(key(SyncCollectionType.Students, ADA))
        laptop.sync()
        phone.edit(version(SyncRowSamples.criterionGrade, 1))
        phone.sync()
        val after = phone.snapshot()
        assertFalse(PullTestDevice.row(SyncRowSamples.student.key) in after)
        // The laptop sent a tombstone for the grade too, which goes before the one of the student and names the grade itself.
        val grade = SyncRowSamples.criterionGrade.key
        assertEquals(PullTestDevice.discardedBy(grade), after[PullTestDevice.entry(grade)])
    }
}
