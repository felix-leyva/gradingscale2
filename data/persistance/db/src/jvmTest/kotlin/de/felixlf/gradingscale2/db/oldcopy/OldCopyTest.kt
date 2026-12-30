package de.felixlf.gradingscale2.db.oldcopy

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PUSH
import de.felixlf.gradingscale2.db.SyncWorld
import de.felixlf.gradingscale2.entities.sync.store.ResyncReason
import de.felixlf.gradingscale2.sync.RoundResult
import de.felixlf.gradingscale2.sync.fake.FakeSyncServer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A database that was copied to another device or put back from a backup (#117), found out by its installation id or, if that
 * came along, by the ack. The names of the pupil Ana tell the versions apart.
 */
class OldCopyTest {
    /** [phone] and [laptop] have Ana, Ben and Cem and are in sync. */
    private class Devices(val phone: CopyRounds, val laptop: CopyRounds) {
        val server get() = phone.world.server

        /** Loses the push with everything that waits; with [isOnServer] only its answer. */
        suspend fun leaveBatchOpen(isOnServer: Boolean, device: CopyRounds = phone) {
            val cutLine: suspend (String) -> Unit = { if (it == PUSH) device.world.network.setOnline(false) }
            if (isOnServer) device.after = cutLine else device.before = cutLine
            assertTrue(device.run() != RoundResult.Done)
            device.before = {}
            device.after = {}
            device.world.network.setOnline(true)
            assertNotNull(device.world.inStore { outbox.batch() })
        }

        /** Everybody syncs until all have the same, which is then [ana]. */
        suspend fun assertAllHave(ana: String?, vararg copies: CopyRounds, message: String = "") {
            val devices = listOf(phone, laptop) + copies
            repeat(2) { devices.forEach { it.sync(message) } }
            devices.forEach {
                assertEquals(ana, it.world.nameOf("ana"), message)
                it.world.assertInSync(message)
            }
            assertEquals(1, devices.map { it.world.names() }.distinct().size, message)
        }
    }

    private fun devicesTest(block: suspend Devices.() -> Unit) = runBlocking {
        val server = FakeSyncServer()
        SyncWorld.open(server, deviceId = "phone").use { phone ->
            SyncWorld.open(server, deviceId = "laptop").use { laptop ->
                listOf("ana", "ben", "cem").forEach { phone.saveStudent(it, "Start") }
                val devices = Devices(CopyRounds(phone), CopyRounds(laptop))
                devices.phone.sync()
                devices.laptop.sync()
                devices.block()
            }
        }
    }

    private fun CopyRounds.sentNames(): List<String> = sent.map { it.body }

    @Test
    fun a_copied_database_sends_nothing_old() = devicesTest {
        phone.world.saveStudent("ben", "Frozen")
        leaveBatchOpen(isOnServer = false)
        phone.world.saveStudent("ana", "Waiting")
        phone.world.copiedTo("tablet", isMarkerCopied = false).use { tablet ->
            val copy = CopyRounds(tablet)
            phone.sync()
            laptop.sync()
            laptop.world.saveStudent("ana", "Laptop")
            laptop.world.saveStudent("ben", "Laptop")
            laptop.sync()

            copy.findOut()
            copy.sync()

            assertEquals(emptyList(), copy.sentNames())
            assertEquals("tablet-copy-1", copy.deviceId())
            assertEquals("phone", phone.deviceId())
            assertAllHave("Laptop", copy)
        }
    }

    /** What the original never sent is only in the copy now, if the original is lost. */
    @Test
    fun a_copy_brings_what_the_server_never_had() = devicesTest {
        phone.world.saveStudent("dan", "New")
        phone.world.saveStudent("ana", "Waiting")
        phone.world.copiedTo("tablet", isMarkerCopied = false).use { tablet ->
            val copy = CopyRounds(tablet)
            copy.findOut()
            copy.sync()
            assertEquals("New", tablet.nameOf("dan"))
            assertAllHave("Waiting", copy)
        }
    }

    /** A batch in the copy with a lower number than the ack, one with the same, and none. */
    @Test
    fun a_copy_with_the_same_marker_is_found_by_the_ack() = listOf("older batch", "same number", "no batch").forEach { case ->
        devicesTest {
            phone.world.saveStudent("ana", "Old")
            if (case != "no batch") leaveBatchOpen(isOnServer = false)
            phone.world.copiedTo("clone", isMarkerCopied = true).use { clone ->
                val copy = CopyRounds(clone)
                if (case == "same number") phone.world.replaceOpenBatch()
                phone.sync(case)
                if (case == "older batch") {
                    phone.world.saveStudent("ben", "Next")
                    phone.sync(case)
                }
                laptop.sync(case)
                laptop.world.saveStudent("ana", "Laptop")
                laptop.sync(case)
                val entriesBefore = clone.driver.rows("SELECT k1 FROM syncable")

                assertEquals(RoundResult.TryLater, copy.run(), case)

                assertEquals("clone-copy-1", copy.deviceId(), case)
                assertEquals(entriesBefore, clone.driver.rows("SELECT k1 FROM syncable WHERE status = 'OLD_COPY'"), case)
                assertEquals(RoundResult.Done, copy.run(), case)
                assertEquals(emptyList(), copy.sentNames(), case)
                assertAllHave("Laptop", copy, message = case)
            }
        }
    }

    /** The open batch gets another content under the same number, as it happens when two copies freeze for themselves. */
    private suspend fun SyncWorld.replaceOpenBatch() {
        inStore { outbox.release(checkNotNull(outbox.batch()).id) }
        driver.sql("UPDATE sync_state SET next_seq = next_seq - 1")
        saveStudent("cem", "Phone")
    }

    /** An app version that burnt a number without a name, or a burn of the other copy: this batch can still be a newer one. */
    @Test
    fun an_ack_of_the_own_number_without_the_own_name_releases_nothing() = listOf("burn-of-the-other", "other", null).forEach { name ->
        devicesTest {
            phone.world.saveStudent("ana", "Old")
            leaveBatchOpen(isOnServer = false)
            val seq = assertNotNull(phone.world.inStore { outbox.batch() }).seq
            val ack = buildJsonObject {
                put("seq", seq)
                name?.let { put("batch", it) }
                put("at", 1)
                put("epoch", 1)
            }
            server.write("users/uid-1/meta/acks/phone", ack)
            laptop.world.saveStudent("ana", "Laptop")
            laptop.sync()
            phone.sent.clear()

            assertEquals(RoundResult.TryLater, phone.run(), "$name")

            assertEquals("phone-copy-1", phone.deviceId(), "$name")
            assertEquals(emptyList(), phone.sentNames(), "$name")
            assertAllHave("Laptop", message = "$name")
        }
    }

    @Test
    fun the_own_batch_or_its_burn_in_the_ack_is_no_copy() = devicesTest {
        phone.world.saveStudent("ana", "Landed")
        leaveBatchOpen(isOnServer = true)
        phone.sync()
        assertEquals("phone", phone.deviceId())

        phone.world.saveStudent("ana", "Burnt")
        leaveBatchOpen(isOnServer = false)
        val batch = assertNotNull(phone.world.inStore { outbox.batch() })
        val burn = buildJsonObject {
            put("seq", batch.seq)
            put("batch", "burn-${batch.id}")
            put("at", 1)
            put("epoch", 1)
        }
        server.write("users/uid-1/meta/acks/phone", burn)

        assertAllHave("Burnt")
        assertEquals("phone", phone.deviceId())
    }

    @Test
    fun the_last_send_in_a_copy_that_nobody_noticed_sends_and_resets_nothing() = listOf(true, false).forEach { hasBatch ->
        devicesTest {
            phone.world.saveStudent("ana", "Old")
            if (hasBatch) leaveBatchOpen(isOnServer = false)
            phone.world.copiedTo("clone", isMarkerCopied = true).use { clone ->
                val copy = CopyRounds(clone)
                phone.world.saveStudent("ben", "Next")
                phone.sync()
                phone.world.saveStudent("ben", "Last")
                phone.sync()
                val before = clone.driver.dump()

                assertEquals(RoundResult.TryLater, copy.sendOnly(), "$hasBatch")

                assertEquals("phone", copy.deviceId(), "$hasBatch")
                assertEquals(emptyList(), copy.sentNames(), "$hasBatch")
                assertEquals(before, clone.driver.dump(), "$hasBatch")
                copy.sync()
                assertEquals("clone-copy-1", copy.deviceId(), "$hasBatch")
            }
        }
    }

    /** The marker cannot be read when the ack gives the copy away. It is found again in the next round. */
    @Test
    fun without_a_marker_the_ack_resets_nothing_yet() = devicesTest {
        phone.world.copiedTo("clone", isMarkerCopied = true).use { clone ->
            val copy = CopyRounds(clone)
            phone.world.saveStudent("ana", "Phone")
            phone.sync()
            clone.saveStudent("ben", "Clone")
            clone.installation = None
            val before = clone.driver.dump()

            assertEquals(RoundResult.TryLater, copy.run())
            assertEquals(before, clone.driver.dump())

            clone.installation = phone.world.installation
            assertAllHave("Phone", copy)
        }
    }

    /** Both send in turns under one id and one counter: the one that comes second gets a new id. */
    @Test
    fun two_copies_that_run_at_once_part_and_agree() = devicesTest {
        phone.world.copiedTo("clone", isMarkerCopied = true).use { clone ->
            val copy = CopyRounds(clone)
            phone.world.saveStudent("ana", "Phone")
            clone.saveStudent("ben", "Clone")
            copy.sync()
            phone.sync()
            assertEquals(listOf("phone-copy-1", "phone"), listOf(phone.deviceId(), copy.deviceId()))
            clone.saveStudent("ana", "Clone, later")
            copy.sync()
            assertAllHave("Clone, later", copy)
            assertEquals("Clone", phone.world.nameOf("ben"))
        }
    }

    /** One lands first, and the other is refused with its burn too, or has lost the connection meanwhile. */
    @Test
    fun of_two_copies_that_freeze_the_same_number_the_older_value_never_wins() = listOf(true, false).forEach { losesLine ->
        devicesTest {
            phone.world.copiedTo("clone", isMarkerCopied = true).use { clone ->
                val copy = CopyRounds(clone)
                phone.world.saveStudent("ana", "Older")
                var isFirst = true
                phone.before = {
                    if (it == PUSH && isFirst) {
                        isFirst = false
                        clone.saveStudent("ana", "Newer")
                        copy.sync()
                        if (losesLine) phone.world.network.dropNextRequest()
                    }
                }

                val end = phone.run()

                assertEquals(RoundResult.TryLater, end, "$losesLine")
                assertAllHave("Newer", copy, message = "$losesLine")
                assertEquals("phone-copy-1", phone.deviceId(), "$losesLine")
            }
        }
    }

    /** Both on the same database, so the ack that one of them reads is that of the other and no copy's. */
    @Test
    fun two_workers_on_one_database_are_no_copies() = listOf(false, true).forEach { hasBatch ->
        devicesTest {
            phone.world.saveStudent("ana", "One")
            if (hasBatch) leaveBatchOpen(isOnServer = true)
            val other = CopyRounds(phone.world)
            var isFirst = true
            phone.before = {
                if (it == "meta" && isFirst) {
                    isFirst = false
                    other.sync()
                    phone.world.saveStudent("ana", "Two")
                    other.sync()
                }
            }
            phone.run()
            assertEquals("phone", phone.deviceId(), "$hasBatch")
            assertAllHave("Two", message = "$hasBatch")
            assertEquals("phone", phone.deviceId(), "$hasBatch")
        }
    }

    /** Between two pages of the download after a restore: the reason changes, and what the server lost still goes. */
    @Test
    fun a_copy_that_is_found_during_a_download_after_a_restore_starts_anew() = devicesTest {
        phone.world.saveStudent("ben", "Waiting")
        phone.world.saveStudent("dan", "New")
        server.write("users/uid-1/meta/epoch", JsonPrimitive(2))
        server.write("users/uid-1/rows/students~cem", JsonNull)
        val copy = CopyRounds(phone.world, pageLimit = 1)
        var pages = 0
        copy.after = { if (it == "pull" && ++pages == 1) phone.world.network.setOnline(false) }
        copy.run()
        assertEquals(ResyncReason.OTHER_EPOCH, phone.world.inStore { state.read() }.resync?.reason)
        copy.after = {}
        phone.world.network.setOnline(true)
        phone.world.installation = Some("new phone")

        copy.findOut()

        val state = phone.world.inStore { state.read() }
        assertEquals(listOf(ResyncReason.OLD_COPY, 2L, 0L), listOf(state.resync?.reason, state.resync?.epoch, state.cursor))
        copy.sync()
        assertEquals("Start", phone.world.nameOf("ben"), "a restore raises every row, so nobody can say that the change is newer")
        assertEquals("New", phone.world.nameOf("dan"))
        assertNull(phone.world.nameOf("cem"))
        assertAllHave("Start")
    }

    private companion object {
        suspend fun SyncWorld.names(): List<String> = driver.rows("SELECT id, name FROM student ORDER BY id").map { "$it" }

        suspend fun SyncWorld.nameOf(id: String): String? =
            driver.rows("SELECT name FROM student WHERE id = '$id'").singleOrNull()?.get("name")
    }
}
