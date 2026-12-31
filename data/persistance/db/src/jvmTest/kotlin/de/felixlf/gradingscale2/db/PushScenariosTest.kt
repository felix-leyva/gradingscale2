package de.felixlf.gradingscale2.db

import arrow.core.getOrElse
import arrow.core.left
import de.felixlf.gradingscale2.db.CaptureWorld.Companion.assertWritten
import de.felixlf.gradingscale2.db.OldDatabase.dump
import de.felixlf.gradingscale2.db.OldDatabase.rows
import de.felixlf.gradingscale2.db.OldDatabase.sql
import de.felixlf.gradingscale2.db.OldDatabase.value
import de.felixlf.gradingscale2.db.PushSupport.assertInSync
import de.felixlf.gradingscale2.db.PushSupport.entries
import de.felixlf.gradingscale2.db.PushSupport.saveStudent
import de.felixlf.gradingscale2.db.PushSupport.serverRevs
import de.felixlf.gradingscale2.db.PushSupport.serverRow
import de.felixlf.gradingscale2.db.PushSupport.storeTeacherData
import de.felixlf.gradingscale2.db.PushSupport.worker
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.CONFIG
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.META
import de.felixlf.gradingscale2.db.StoppableTransport.Companion.PUSH
import de.felixlf.gradingscale2.db.SyncWorld.Companion.syncTest
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.rubric.Student
import de.felixlf.gradingscale2.entities.sharing.CopyScale
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.ShareOrigin
import de.felixlf.gradingscale2.entities.sharing.SharedCopy
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.sync.PushResult
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Every change reaches the server exactly once, whatever breaks on the way (#110). */
class PushScenariosTest {

    private suspend fun SyncWorld.epoch() = inStore { state.read() }.epoch

    private fun SyncWorld.nameOnServer(rowKey: String) = server.read("users/$uid/rows/$rowKey/v/name").jsonPrimitive.content

    private suspend fun SyncWorld.syncFirst(vararg students: Student) {
        daos.studentDao.upsertStudents(students.toList()).assertWritten()
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
    }

    private suspend fun SyncWorld.loseAnswerOf(request: String): PushResult {
        val transport = StoppableTransport(transport).apply { beforeNext(request) { network.loseNextAnswer() } }
        return worker(transport).push()
    }

    /** The burn of the open batch landed, and its answer got lost. */
    private suspend fun SyncWorld.spendNumber(seq: Long) = server.write(
        "users/$uid/meta/acks/$deviceId",
        buildJsonObject {
            put("seq", seq)
            put("batch", "burn-${driver.value("SELECT id FROM sync_batch")}")
            put("at", 1)
        },
    )

    private suspend fun SyncWorld.loseRequest(request: String): PushResult {
        val transport = StoppableTransport(transport).apply { beforeNext(request) { network.dropNextRequest() } }
        return worker(transport).push()
    }

    @Test
    fun everything_arrives_in_one_batch_and_is_known_afterwards() = syncTest {
        storeTeacherData()

        assertEquals(PushResult.Done, worker().push())

        assertEquals(4, network.requestCount, "meta, config, the batch, meta")
        assertInSync()
        assertEquals(setOf(1L), serverRevs().values.toSet())
        assertEquals(1L, epoch())
        assertEquals(2L, inStore { state.read() }.nextSeq)
        assertEquals(serverRevs().size.toString(), driver.value("SELECT COUNT(*) FROM sync_row WHERE rev = 1 AND deleted = 0"))
        assertEquals(
            listOf("classes", "rubrics"),
            driver.rows("SELECT collection FROM sync_row WHERE body IS NOT NULL ORDER BY collection").map { it["collection"] },
        )
    }

    @Test
    fun nothing_to_send_needs_no_request() = syncTest {
        assertEquals(PushResult.Done, worker().push())
        assertEquals(PushResult.Done, worker().resolve())
        assertEquals(0, network.requestCount)
    }

    @Test
    fun an_answer_lost_after_the_commit_is_found_through_the_ack() = syncTest {
        storeTeacherData()

        assertEquals(PushResult.TryLater, loseAnswerOf(PUSH))
        assertEquals(setOf("UNKNOWN"), entries().map { it.substringAfter(": ") }.toSet())
        assertEquals(null, epoch(), "the epoch is this device's only once it is confirmed")
        val requests = network.requestCount

        assertEquals(PushResult.Done, worker().resolve())
        assertEquals(1, network.requestCount - requests, "the ack is enough")
        assertEquals(1L, epoch())
        assertInSync()
        assertEquals(setOf(1L), serverRevs().values.toSet())
    }

    @Test
    fun an_ack_that_cannot_be_read_keeps_the_batch_as_sent() = syncTest {
        saveStudent("ana", "Ana")
        val transport = StoppableTransport(transport).apply { afterNext(PUSH) { network.dropNextRequest() } }

        assertEquals(PushResult.TryLater, worker(transport).push())
        assertEquals(listOf("ana: SENT"), entries())
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
        assertEquals(mapOf("students~ana" to 1L), serverRevs())
    }

    @Test
    fun a_lost_request_is_sent_again_byte_for_byte() = syncTest {
        saveStudent("ana", "Ana")
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) { network.dropNextRequest() }
        val sut = worker(transport)

        assertEquals(PushResult.TryLater, sut.push())
        assertEquals(emptyMap(), serverRevs())
        saveStudent("ana", "Anna")
        val requests = network.requestCount
        assertEquals(PushResult.Done, sut.push())

        assertEquals(7, network.requestCount - requests, "config once, then meta before and after each of the two batches")
        assertEquals(transport.sent[0].body, transport.sent[1].body)
        assertEquals(3, transport.sent.size, "the edit goes with its own batch")
        assertInSync()
        assertEquals(mapOf("students~ana" to 2L), serverRevs())
    }

    @Test
    fun without_a_first_answer_nothing_is_frozen() = syncTest {
        saveStudent("ana", "Ana")

        listOf(META, CONFIG).forEach { request ->
            assertEquals(PushResult.TryLater, loseRequest(request), request)
            assertEquals(listOf("ana: PENDING"), entries(), request)
        }
    }

    @Test
    fun a_late_duplicate_before_the_resend_is_confirmed_once() = syncTest {
        saveStudent("ana", "Ana")
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) { network.holdNextRequest() }
        assertEquals(PushResult.TryLater, worker(transport).push())

        transport.beforeNext(PUSH) { network.deliverHeld() }
        assertEquals(PushResult.Done, worker(transport).push())

        assertEquals(2, transport.sent.size, "the second one was refused")
        assertInSync()
        assertEquals(mapOf("students~ana" to 1L), serverRevs())
    }

    @Test
    fun a_late_duplicate_after_the_resend_changes_nothing() = syncTest {
        saveStudent("ana", "Ana")
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) { network.holdNextRequest() }
        assertEquals(PushResult.TryLater, worker(transport).push())
        assertEquals(PushResult.Done, worker(transport).push())

        network.deliverHeld()

        assertInSync()
        assertEquals(mapOf("students~ana" to 1L), serverRevs())
        saveStudent("ana", "Anna")
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
        assertEquals(mapOf("students~ana" to 2L), serverRevs())
    }

    @Test
    fun an_edit_a_deletion_and_a_new_row_while_sending_go_with_the_next_batch() = syncTest {
        syncFirst(Student("ana", "Ana"), Student("ben", "Ben"), Student("cem", "Cem"))
        listOf("ana", "ben").forEach { saveStudent(it, "First edit") }
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) {
            saveStudent("ana", "Second edit")
            daos.studentDao.deleteStudent("ben").assertWritten()
            saveStudent("dana", "Dana")
            assertEquals(listOf("ana: SENDING", "ben: SENDING", "ana: PENDING", "ben: PENDING", "dana: PENDING"), entries())
        }

        assertEquals(PushResult.Done, worker(transport).push())

        assertEquals(2, transport.sent.size)
        assertInSync()
        assertEquals(mapOf("students~ana" to 3L, "students~ben" to 3L, "students~cem" to 1L, "students~dana" to 1L), serverRevs())
        assertEquals("Second edit", nameOnServer("students~ana"))
    }

    @Test
    fun a_row_that_comes_back_while_its_deletion_is_sent_is_alive_in_the_end() = syncTest {
        syncFirst(Student("ana", "Ana"))
        val deleted = daos.studentDao.deleteStudent("ana").getOrElse { error("not deleted") }
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) { daos.studentDao.restoreStudent(deleted).assertWritten() }

        assertEquals(PushResult.Done, worker(transport).push())

        assertInSync()
        assertEquals(mapOf("students~ana" to 3L), serverRevs())
        assertEquals("Ana", nameOnServer("students~ana"))
    }

    @Test
    fun an_edit_back_to_what_was_sent_meanwhile_sends_nothing_more() = syncTest {
        saveStudent("ana", "Ana")
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) {
            saveStudent("ana", "Anna")
            saveStudent("ana", "Ana")
        }

        assertEquals(PushResult.Done, worker(transport).push())
        assertEquals(1, transport.sent.size)
        assertInSync()
    }

    @Test
    fun a_deleted_class_keeps_its_name_on_the_server_and_a_student_does_not() = syncTest {
        storeTeacherData()
        assertEquals(PushResult.Done, worker().push())
        val content = assertNotNull(serverRow("classes~k1")["v"])

        daos.evaluationDao.deleteEvaluation("e1").assertWritten()
        daos.classDao.deleteClass("k1").assertWritten()
        daos.studentDao.deleteStudent("ben").assertWritten()
        assertEquals(PushResult.Done, worker().push())

        assertInSync()
        assertEquals(content, serverRow("classes~k1")["v"])
        assertEquals(null, serverRow("students~ben")["v"])
        assertEquals("1", driver.value("SELECT body IS NOT NULL FROM sync_row WHERE k1 = 'k1' AND k2 = '' AND deleted = 1"))
        assertEquals("1", driver.value("SELECT hash IS NULL AND body IS NULL FROM sync_row WHERE k1 = 'ben' AND deleted = 1"))
    }

    /** The version that the server had last. An edit that was never sent goes with the rubric. */
    @Test
    fun a_deleted_rubric_keeps_its_synced_version_on_the_server_unless_that_is_damaged() = listOf(false, true).forEach { isDamaged ->
        syncTest {
            storeTeacherData()
            assertEquals(PushResult.Done, worker().push())
            val content = assertNotNull(serverRow("rubrics~r1")["v"])

            driver.sql("UPDATE rubric SET name = 'Never sent' WHERE id = 'r1'")
            if (isDamaged) driver.sql("UPDATE sync_row SET body = '{\"id\":\"r1\"}' WHERE collection = 'rubrics' AND k1 = 'r1'")
            daos.evaluationDao.deleteEvaluation("e1").assertWritten()
            assertTrue(daos.rubricDao.deleteRubric("r1").isRight())
            assertEquals(PushResult.Done, worker().push())

            assertInSync()
            val expected = content.takeIf { !isDamaged }
            assertEquals(expected, serverRow("rubrics~r1")["v"], "$isDamaged")
            assertNotNull(serverRow("rubrics~r1")["deletedAt"])
            val body = driver.value("SELECT body FROM sync_row WHERE collection = 'rubrics' AND k1 = 'r1' AND deleted = 1")
            assertEquals(expected?.jsonObject?.get("body"), body?.let(Json::parseToJsonElement)?.jsonObject?.get("body"), "$isDamaged")
        }
    }

    /** Only a copy of older data can have a lower number than the server. The round, not the push, makes a new device of it. */
    @Test
    fun a_counter_behind_the_ack_sends_nothing() = syncTest {
        syncFirst(Student("ana", "Ana"))
        saveStudent("ana", "Anna")
        assertEquals(PushResult.Done, worker().push())
        driver.sql("UPDATE sync_state SET next_seq = 1")
        saveStudent("ben", "Ben")
        val before = driver.dump()
        val transport = StoppableTransport(transport)

        assertIs<PushResult.OldCopy>(worker(transport).push())

        assertEquals(before, driver.dump())
        assertEquals(0, transport.sent.size + transport.burns.size)
    }

    @Test
    fun a_counter_ahead_of_the_ack_is_kept() = syncTest {
        driver.sql("UPDATE sync_state SET next_seq = 9")
        syncFirst(Student("ana", "Ana"))
        assertEquals(10L, inStore { state.read() }.nextSeq)
        assertEquals(JsonPrimitive(9), server.read("users/$uid/meta/acks/$deviceId/seq"))
    }

    @Test
    fun another_epoch_than_the_own_freezes_nothing_and_stays() = mapOf<String, suspend SyncWorld.() -> Unit>(
        "never downloaded" to { driver.sql("UPDATE sync_state SET epoch = NULL") },
        "changed" to { server.write("users/$uid/meta/epoch", JsonPrimitive(2)) },
        "gone on the server" to { server.write("users/$uid/meta/epoch", JsonNull) },
    ).forEach { (name, change) ->
        syncTest {
            syncFirst(Student("ana", "Ana"))
            saveStudent("ana", "Anna")
            change()
            val before = driver.dump()

            assertEquals(PushResult.FullResyncNeeded, worker().push(), name)

            assertEquals(before, driver.dump(), name)
            assertEquals(mapOf("students~ana" to 1L), serverRevs(), name)
        }
    }

    @Test
    fun a_batch_that_did_not_create_the_epoch_does_not_store_one() = syncTest {
        syncFirst(Student("ana", "Ana"))
        saveStudent("ana", "Anna")
        assertEquals(PushResult.TryLater, loseAnswerOf(PUSH))
        driver.sql("UPDATE sync_state SET epoch = NULL")

        assertEquals(PushResult.Done, worker().resolve())
        assertEquals(null, epoch())
    }

    @Test
    fun the_data_of_another_account_or_device_is_not_touched() = listOf(true, false).forEach { isBatchOpen ->
        listOf("uid = 'uid-2'", "device_id = 'device-2'", "uid = NULL", "device_id = NULL").forEach { owner ->
            syncTest {
                saveStudent("ana", "Ana")
                if (isBatchOpen) assertEquals(PushResult.TryLater, loseRequest(PUSH))
                driver.sql("UPDATE sync_state SET $owner")
                val before = driver.dump()
                val requests = network.requestCount

                assertEquals(PushResult.StateMismatch, worker().push(), owner)
                assertEquals(PushResult.StateMismatch, worker().resolve(), owner)

                assertEquals(requests, network.requestCount, owner)
                assertEquals(before, driver.dump(), owner)
            }
        }
    }

    @Test
    fun an_account_that_changes_during_a_request_stops_every_write_after_it() = listOf(META, CONFIG, PUSH).forEach { request ->
        syncTest {
            saveStudent("ana", "Ana")
            val transport = StoppableTransport(transport)
            var before = emptyMap<String, List<Map<String, String?>>>()
            transport.afterNext(request) {
                driver.sql("UPDATE sync_state SET uid = 'uid-2'")
                before = driver.dump()
            }

            assertEquals(PushResult.StateMismatch, worker(transport).push(), request)
            assertEquals(before, driver.dump(), request)
        }
    }

    @Test
    fun changes_that_change_nothing_are_dropped_offline() = syncTest {
        storeTeacherData()
        assertEquals(PushResult.Done, worker().push())
        network.setOnline(false)
        val requests = network.requestCount
        daos.rubricDao.upsertRubric(CaptureWorld.rubric1).assertWritten()
        saveStudent("eve", "Eve")
        daos.studentDao.deleteStudent("eve").assertWritten()
        assertEquals(listOf("r1: PENDING", "eve: PENDING"), entries())

        assertEquals(PushResult.Done, worker().push())
        assertEquals(emptyList(), entries())

        daos.rubricDao.upsertRubric(CaptureWorld.rubric1).assertWritten()
        saveStudent("ben", "Benno")
        assertEquals(PushResult.TryLater, worker().push())
        assertEquals(listOf("ben: PENDING"), entries(), "the count of pending changes is right without a server")
        assertEquals(requests, network.requestCount)
    }

    /** What the server has is only known once the batch is settled. */
    @Test
    fun beside_an_open_batch_nothing_is_dropped() = syncTest {
        saveStudent("ana", "Ana")
        assertEquals(PushResult.TryLater, loseRequest(PUSH))
        daos.studentDao.deleteStudent("ana").assertWritten()
        network.setOnline(false)

        assertEquals(PushResult.TryLater, worker().push())
        assertEquals(listOf("ana: UNKNOWN", "ana: PENDING"), entries(), "sync_row does not know the row yet, so it looks like nothing")

        network.setOnline(true)
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
        assertEquals(mapOf("students~ana" to 2L), serverRevs())
    }

    @Test
    fun a_pause_gives_the_open_batch_up_and_freezes_no_new_one() = mapOf(
        SyncPause.WRITING_PAUSED to ("pushEnabled" to JsonPrimitive(false)),
        SyncPause.APP_TOO_OLD to ("minWriteSchema" to JsonPrimitive(2)),
    ).forEach { (reason, setting) ->
        syncTest {
            saveStudent("ana", "Ana")
            server.write("config/sync/${setting.first}", setting.second)
            assertEquals(PushResult.Paused(reason), worker().push())
            assertEquals(listOf("ana: PENDING"), entries())

            server.write("config/sync/${setting.first}", JsonNull)
            assertEquals(PushResult.TryLater, loseRequest(PUSH))
            server.write("config/sync/${setting.first}", setting.second)
            val transport = StoppableTransport(transport)
            assertEquals(PushResult.Paused(reason), worker(transport).push())
            assertEquals(listOf("ana: PENDING"), entries(), "a pull may run")
            assertEquals(emptyList(), transport.sent)
            assertEquals(PushResult.Done, worker().resolve())

            server.write("config/sync/${setting.first}", JsonNull)
            assertEquals(PushResult.Done, worker().push())
            assertInSync()
            assertEquals(mapOf("students~ana" to 1L), serverRevs())
        }
    }

    @Test
    fun a_batch_that_arrived_is_confirmed_even_while_writing_is_paused() = syncTest {
        saveStudent("ana", "Ana")
        assertEquals(PushResult.TryLater, loseAnswerOf(PUSH))
        server.write("config/sync/pushEnabled", JsonPrimitive(false))

        assertEquals(PushResult.Done, worker().resolve())
        assertInSync()
    }

    /** Rev and hash are in the entries, and only the base of the rows is lost. */
    @Test
    fun a_damaged_stored_batch_is_confirmed_by_its_ack() = syncTest {
        storeTeacherData()
        assertEquals(PushResult.TryLater, loseAnswerOf(PUSH))
        driver.sql("UPDATE sync_batch SET body = '{'")
        val transport = StoppableTransport(transport)

        assertEquals(PushResult.Done, worker(transport).resolve())

        assertInSync()
        assertEquals(1L, epoch())
        assertEquals("0", driver.value("SELECT COUNT(*) FROM sync_row WHERE hash IS NULL OR body IS NOT NULL OR rev <> 1"))
        assertEquals(0, transport.sent.size + transport.burns.size)
    }

    @Test
    fun a_damaged_stored_batch_does_not_replace_the_epoch() = syncTest {
        syncFirst(Student("ben", "Ben"))
        driver.sql("UPDATE sync_state SET epoch = 3")
        server.write("users/$uid/meta/epoch", JsonPrimitive(3))
        saveStudent("ana", "Ana")
        assertEquals(PushResult.TryLater, loseAnswerOf(PUSH))
        driver.sql("UPDATE sync_batch SET body = '{'")

        assertEquals(PushResult.Done, worker().resolve())
        assertEquals(3L, epoch())
    }

    @Test
    fun a_damaged_stored_batch_whose_number_is_spent_goes_back() = syncTest {
        saveStudent("ana", "Ana")
        assertEquals(PushResult.TryLater, loseRequest(PUSH))
        driver.sql("UPDATE sync_batch SET body = '{'")
        spendNumber(1)
        val transport = StoppableTransport(transport)

        assertEquals(PushResult.Done, worker(transport).resolve())
        assertEquals(listOf("ana: PENDING"), entries())
        assertEquals(0, transport.sent.size + transport.burns.size)
    }

    @Test
    fun a_damaged_stored_batch_that_never_arrived_is_burnt_and_not_sent() = syncTest {
        saveStudent("ana", "Ana")
        assertEquals(PushResult.TryLater, loseRequest(PUSH))
        driver.sql("UPDATE sync_batch SET body = '{'")
        val transport = StoppableTransport(transport)

        assertEquals(PushResult.Done, worker(transport).resolve())
        assertEquals(listOf("ana: PENDING"), entries())
        assertEquals(listOf(1L), transport.burns.map { it.seq })
        assertEquals(emptyList(), transport.sent)

        assertEquals(PushResult.Done, worker(transport).push())
        assertInSync()
        assertEquals(mapOf("students~ana" to 1L), serverRevs())
    }

    @Test
    fun an_imported_copy_is_sent_like_own_items() = syncTest {
        val scale = CaptureWorld.scale("copy", "g1" to 0.5, "g2" to 0.0)
        val shareId = ShareId.random()
        val origin = ShareOrigin(shareId, country = "ES", city = null, importedAt = 1)
        sharedCopyDao.insert(SharedCopy(CopyScale.New(scale, shareId), rubric = null, origin)).assertWritten()

        assertEquals(PushResult.Done, worker().push())

        assertInSync()
        assertEquals(setOf("gradeScales~copy", "grades~g1", "grades~g2"), serverRevs().keys)
        assertEquals(JsonPrimitive(shareId.value), server.read("users/$uid/rows/gradeScales~copy/v/sourceShareId"))
    }

    @Test
    fun a_batch_whose_number_was_spent_goes_again_under_a_new_one() = syncTest {
        saveStudent("ana", "Ana")
        assertEquals(PushResult.TryLater, loseRequest(PUSH))
        spendNumber(1)

        assertEquals(PushResult.Done, worker().resolve())
        assertEquals(listOf("ana: PENDING"), entries())

        assertEquals(PushResult.Done, worker().push())
        assertInSync()
        assertEquals(mapOf("students~ana" to 1L), serverRevs())
        assertEquals(JsonPrimitive(2), server.read("users/$uid/meta/acks/$deviceId/seq"))
    }

    @Test
    fun a_smaller_ack_does_not_spend_the_number() = syncTest {
        syncFirst(Student("ana", "Ana"))
        saveStudent("ana", "Anna")
        assertEquals(PushResult.TryLater, loseRequest(PUSH))
        val transport = StoppableTransport(transport)

        assertEquals(PushResult.Done, worker(transport).resolve())

        assertEquals(listOf(2L), transport.sent.map { it.seq })
        assertInSync()
    }

    @Test
    fun a_missing_token_pauses_and_a_frozen_batch_stays_as_it_is() = syncTest {
        saveStudent("ana", "Ana")
        val token = accounts.token
        val transport = StoppableTransport(transport)
        transport.beforeNext(PUSH) { accounts.token = AccountError.SessionExpired.left() }

        assertEquals(PushResult.Paused(SyncPause.SIGN_IN_EXPIRED), worker(transport).push())
        assertEquals(listOf("ana: SENDING"), entries())
        assertEquals(PushResult.Paused(SyncPause.SIGN_IN_EXPIRED), worker().push())

        accounts.token = FakeAccountService.signedIn("uid-2").token
        assertEquals(PushResult.Paused(SyncPause.OTHER_ACCOUNT), worker().push())

        accounts.token = token
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
    }

    @Test
    fun a_write_the_database_refuses_loses_nothing() = syncTest {
        syncFirst(Student("ben", "Ben"))
        listOf("INSERT INTO sync_batch", "SET next_seq", "SET status = ", "INSERT OR REPLACE INTO sync_row", "DELETE FROM sync_batch")
            .forEachIndexed { index, statement ->
                saveStudent("ana", "Edit $index")
                driver.failOn = statement
                assertEquals(PushResult.TryLater, worker().push(), statement)
                driver.failOn = null
                assertEquals(PushResult.Done, worker().push(), statement)
                assertInSync(statement)
                assertEquals(index + 1L, serverRevs()["students~ana"], statement)
            }
    }

    @Test
    fun twelve_hundred_rows_go_in_three_batches() = syncTest {
        val students = (1..1_200).map { Student("s$it", "Name $it") }
        daos.studentDao.upsertStudents(students).assertWritten()
        val transport = StoppableTransport(transport)

        assertEquals(PushResult.Done, worker(transport).push())

        assertEquals(3, transport.sent.size)
        assertEquals(8, network.requestCount, "meta and config once, then two for each batch")
        assertInSync()
        assertEquals(1_200, serverRevs().size)
        assertEquals(setOf(1L), serverRevs().values.toSet())

        network.setOnline(false)
        inStore { students.forEach { changes.mark(RowKey(SyncCollectionType.Students, persistentListOf(it.id))) } }
        assertEquals(1_200, entries().size)
        assertEquals(PushResult.Done, worker().push())
        assertEquals(emptyList(), entries())
    }

    @Test
    fun a_bad_row_fails_alone_and_goes_once_it_is_repaired() = syncTest {
        storeTeacherData()
        driver.sql("UPDATE grade_scale SET total_points = 0.0")

        assertEquals(PushResult.Done, worker().push())

        assertEquals(listOf("scale-a: FAILED", "a1: PENDING", "a2: PENDING", "a3: PENDING"), entries().sortedByDescending { it.length })
        assertEquals("INVALID_VALUE", driver.value("SELECT last_error FROM syncable WHERE status = 'FAILED'"))
        assertEquals(0, serverRevs().keys.count { it.startsWith("grade") })

        driver.sql("UPDATE grade_scale SET total_points = 15.0")
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
        assertEquals(setOf(1L), serverRevs().values.toSet())
    }

    @Test
    fun a_damaged_rubric_is_not_deleted_on_the_server() = syncTest {
        storeTeacherData()
        assertEquals(PushResult.Done, worker().push())
        driver.sql("UPDATE rubric SET level_mode_type = 'FUTURE'")
        saveStudent("ben", "Benno")

        assertEquals(PushResult.Done, worker().push())

        assertEquals(listOf("r1: FAILED"), entries())
        assertEquals("DAMAGED", driver.value("SELECT last_error FROM syncable"))
        assertEquals(1L, serverRevs()["rubrics~r1"])
        assertEquals("Benno", nameOnServer("students~ben"))
    }

    @Test
    fun held_rows_and_children_of_a_held_tombstone_wait() = syncTest {
        storeTeacherData()
        assertEquals(PushResult.Done, worker().push())
        suspend fun park(rowKey: String, body: String, reason: String) =
            driver.sql("INSERT INTO sync_parked (row_key, rev, body, reason, app_version) VALUES ('$rowKey', 2, '$body', '$reason', '1')")
        park("classes~k1", """{"rev":2,"deletedAt":1}""", "IN_USE")
        park("students~ben", """{"rev":2}""", "UNDECODABLE")
        saveStudent("ben", "Benno")
        daos.classDao.renameClass("k1", "10b").assertWritten()
        daos.classDao.addMembers("k1", listOf("dana"), listOf(Student("dana", "Dana"))).assertWritten()

        assertEquals(PushResult.Done, worker().push())

        assertEquals(1L, serverRevs()["students~dana"])
        assertEquals(1L, serverRevs()["classes~k1"])
        assertEquals(1L, serverRevs()["students~ben"])
        assertEquals(null, serverRevs()["classMembers~k1~dana"])
        assertEquals(1L, serverRevs()["rosterRows~e1~dana"], "its parents are not held")
        driver.sql("DELETE FROM sync_parked")
        assertEquals(PushResult.Done, worker().push())
        assertInSync()
    }
}
