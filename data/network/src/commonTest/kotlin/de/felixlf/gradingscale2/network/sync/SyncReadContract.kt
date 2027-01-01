package de.felixlf.gradingscale2.network.sync

import arrow.core.getOrElse
import arrow.core.left
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.sync.DecodeProblem
import de.felixlf.gradingscale2.entities.sync.RowWrite
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import de.felixlf.gradingscale2.entities.sync.transport.PullPage
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Lost answers, paging, tokens, the doorbell and what may be printed. Run against the fake and against the emulator. */
abstract class SyncReadContract {
    protected abstract suspend fun newServer(): SyncTestServer

    private fun contract(test: suspend SyncContractSession.() -> Unit) = syncContract(::newServer, test = test)

    private val student = SyncContractItems.student

    private suspend fun SyncContractSession.page(since: Long = 0, until: Long = Long.MAX_VALUE, limit: Int = 100): PullPage =
        phone.transport.pull(since, until, limit).getOrElse { error("pull failed: $it") }

    private suspend fun SyncContractSession.allKeys(limit: Int): Set<String> {
        val keys = mutableSetOf<String>()
        var since: Long? = 0
        var pages = 0
        while (since != null) {
            val page = page(since = since, limit = limit)
            keys += page.rows.map { it.rowKey }
            since = page.nextSince
            check(++pages < 50) { "Paging does not advance" }
        }
        return keys
    }

    @Test
    fun aLostAnswerIsUnclearAndTheAckTellsThatItArrived() = contract {
        val batch = phone.batch(upsert(student), createsEpoch = true)
        server.loseNextAnswer()

        assertEquals(PushOutcome.Unclear, phone.transport.push(batch))

        assertEquals(batch.id, phone.ack()?.batch)
        assertEquals(PushOutcome.Refused, phone.transport.push(batch))
        assertEquals(1, page().rows.single().rev)
    }

    @Test
    fun aDroppedRequestLeavesNoAckAndCanBeSentAgain() = contract {
        val batch = phone.batch(upsert(student), createsEpoch = true)
        server.dropNextRequest()

        assertEquals(PushOutcome.Unclear, phone.transport.push(batch))

        assertNull(phone.ack())
        assertEquals(PushOutcome.Committed, phone.transport.push(batch))
        assertEquals(batch.id, phone.ack()?.batch)
    }

    @Test
    fun aHeldRequestLandsWhenItIsDelivered() = contract {
        val batch = phone.batch(upsert(student), createsEpoch = true)
        server.holdNextRequest()
        assertEquals(PushOutcome.Unclear, phone.transport.push(batch))
        assertNull(phone.ack())

        server.deliverHeld()

        assertEquals(batch.id, phone.ack()?.batch)
    }

    @Test
    fun aLateDuplicateOfAResentBatchChangesNothing() = contract {
        val batch = phone.batch(upsert(student), createsEpoch = true)
        server.holdNextRequest()
        assertEquals(PushOutcome.Unclear, phone.transport.push(batch))
        assertEquals(PushOutcome.Committed, phone.transport.push(batch))
        val committed = server.read(path(""))

        server.deliverHeld()

        assertEquals(committed, server.read(path("")))
    }

    @Test
    fun pagesCoverAllRowsAlsoWhenOneBatchIsBiggerThanAPage() = contract {
        val batches = listOf("a" to 5, "b" to 2, "c" to 2, "d" to 1).map { SyncContractItems.students(it.first, it.second) }
        batches.forEachIndexed { index, students ->
            phone.commit(*students.map { upsert(it) }.toTypedArray(), createsEpoch = index == 0)
        }
        val expected = batches.flatten().map(::keyOf).toSet()

        listOf(1, 2, 3, 6, 9, 10, 100).forEach { assertEquals(expected, allKeys(limit = it), "limit $it") }

        val first = page(limit = 3)
        assertTrue(first.rows.size >= 5, "the first batch comes whole")
        assertNotNull(first.nextSince)
        assertNull(page(limit = 100).nextSince)
    }

    @Test
    fun aPullIsBoundedOnBothSidesAndInclusive() = contract {
        assertEquals(0, page().rows.size)
        assertNull(page().nextSince)
        val older = SyncContractItems.students("older", 2)
        val newer = SyncContractItems.students("newer", 2)
        phone.commit(*older.map { upsert(it) }.toTypedArray(), createsEpoch = true)
        val olderAt = assertNotNull(phone.ack()).at
        var newerAt = olderAt
        var rev = 1L
        while (newerAt == olderAt) {
            phone.commit(*newer.map { upsert(it, rev) }.toTypedArray())
            newerAt = assertNotNull(phone.ack()).at
            rev++
        }

        assertEquals(older.map(::keyOf), page(until = olderAt).rows.map { it.rowKey })
        assertEquals(newer.map(::keyOf), page(since = newerAt).rows.map { it.rowKey })
        assertEquals(newer.map(::keyOf).toSet(), page(since = olderAt + 1).rows.map { it.rowKey }.toSet())
    }

    @Test
    fun aFullPageWithAnUnreadableRowStillHasANextPage() = contract {
        val written = listOf("a" to 1000L, "b" to 2000L, "c" to 3000L).associate { (id, at) ->
            id to buildJsonObject {
                put("c", "students")
                put("s", 1)
                if (id == "b") put("rev", "not a number") else put("rev", 1)
                put("updatedAt", at)
                put("by", "phone")
            }
        }
        written.forEach { (id, row) -> server.write(path("rows/students~$id"), row) }

        val first = page(limit = 2)

        assertEquals(listOf("students~a"), first.rows.map { it.rowKey })
        val unreadable = first.unreadable.single()
        assertEquals("students~b", unreadable.rowKey)
        assertEquals(DecodeProblem.BAD_ENVELOPE, unreadable.problem)
        assertNull(unreadable.rev)
        assertEquals<JsonElement>(written.getValue("b"), unreadable.source)
        assertEquals(2000, first.newestUpdatedAt)
        assertEquals(2000, first.nextSince)
        assertEquals(setOf("students~a", "students~c"), allKeys(limit = 2))
    }

    @Test
    fun aRowOfANewerAppKeepsWhatThisOneCannotRead() = contract {
        val written = buildJsonObject {
            put("c", "notes")
            put("s", 7)
            put("rev", 3)
            put("updatedAt", 1000L)
            put("by", "phone")
            put("later", "envelope")
            put("v", buildJsonObject { put("text", "content") })
        }
        server.write(path("rows/notes~n"), written)

        val row = page().rows.single()

        assertEquals(DecodeProblem.UNKNOWN_COLLECTION.left(), row.content)
        assertEquals(written, row.source)
    }

    @Test
    fun aTokenOfAnotherAccountIsAnErrorAndNothingIsSent() = contract {
        val wrong = device("phone", FakeAccountService.signedIn("somebody-else"))
        val other = TransportError.OtherAccount

        assertEquals(PushOutcome.NotSent(other), wrong.transport.push(wrong.batch(upsert(student), createsEpoch = true)))
        assertEquals(other.left(), wrong.transport.meta())
        assertEquals(other.left(), wrong.transport.config())
        assertEquals(other.left(), wrong.transport.isAccountDeleting())
        assertEquals(other, wrong.transport.pull(0, 1, 1).leftOrNull())
        assertEquals(DoorbellSignal.Lost, wrong.transport.doorbell().first())
        assertEquals(0, server.requestCount)
    }

    @Test
    fun withoutAUsableTokenNothingIsSent() = contract {
        val expected = mapOf(
            AccountError.NotSignedIn to TransportError.SignInNeeded,
            AccountError.SessionExpired to TransportError.SignInNeeded,
            AccountError.Offline to TransportError.Unreachable,
        )

        expected.forEach { (accountError, error) ->
            val device = device("phone", FakeAccountService(accountError.left()))
            assertEquals(PushOutcome.NotSent(error), device.transport.push(device.batch(upsert(student))))
            assertEquals(error.left(), device.transport.meta())
        }
        assertEquals(0, server.requestCount)
    }

    @Test
    fun theDoorbellRingsOnConnectAndAfterAWriteOfAnotherDevice() = contract {
        val signals = Channel<DoorbellSignal>(Channel.UNLIMITED)
        coroutineScope {
            val listening = launch { phone.transport.doorbell().collect { signals.send(it) } }
            assertEquals(DoorbellSignal.Rang, signals.receive())

            laptop.commit(upsert(student), createsEpoch = true)

            assertEquals(DoorbellSignal.Rang, signals.receive())
            listening.cancel()
        }
    }

    @Test
    fun aDoorbellTheRulesRefuseReportsThatThereIsNoStream() = contract {
        val anonymous = device("tablet", FakeAccountService.signedIn(UID, provider = "anonymous"))

        val signals = anonymous.transport.doorbell().take(2).toList()

        assertEquals(listOf(DoorbellSignal.Lost, DoorbellSignal.Lost), signals, "it keeps trying instead of ending")
    }

    @Test
    fun nothingPrintableHoldsAPupilName() = contract {
        val kept = buildJsonObject { put("name", PUPIL_NAME) }
        val rows = listOf(upsert(student), RowWrite.Tombstone("classes~x", SyncCollectionType.Classes, 1, kept))
        val batch = phone.batch(upsert(student), createsEpoch = true)

        val outcome = phone.transport.push(batch)
        val page = page()

        val printed = listOf<Any?>(batch, outcome, page, phone.transport.meta(), rows)
        printed.forEach { assertFalse(PUPIL_NAME in it.toString(), "a pupil name is printed") }
        assertEquals(1, page.rows.size)
    }
}
