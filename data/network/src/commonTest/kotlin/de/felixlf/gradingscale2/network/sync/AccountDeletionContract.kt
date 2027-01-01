package de.felixlf.gradingscale2.network.sync

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import de.felixlf.gradingscale2.sync.fake.unsignedIdToken
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** The two online steps of deleting an account (architecture §13.3). Run against the fake and against the emulator. */
abstract class AccountDeletionContract {
    protected abstract suspend fun newServer(): SyncTestServer

    private val student = SyncContractItems.student
    private val epochAlone = FrozenBatch(id = "epoch", seq = 1, body = """{"meta/epoch":1}""")

    private fun contract(test: suspend SyncContractSession.() -> Unit) = syncContract(::newServer, test = test)

    private fun SyncContractSession.deletion(accounts: FakeAccountService = FakeAccountService.signedIn(UID)): AccountDeletionServer =
        server.deletion(accounts)

    private suspend fun SyncContractSession.marker() = server.read("accountState/$UID")

    private suspend fun SyncContractSession.tree() = server.read(path(""))

    private suspend fun SyncContractSession.assertNoWrite(batch: FrozenBatch, from: SyncTestDevice) {
        val before = tree()
        assertEquals(PushOutcome.Refused, from.transport.push(batch))
        assertEquals(before, tree())
    }

    /** Signed in as the teacher, but the server is sent the token of somebody else. */
    private fun forgedToken() = AccountIdToken(UID, unsignedIdToken("other", provider = "password")).right()

    /** The devices keep the tokens they had before the marker. */
    @Test
    fun afterTheMarkerNoDeviceCanWrite() = contract {
        phone.commit(upsert(student), createsEpoch = true)
        laptop.commit(upsert(SyncContractItems.schoolClass))

        assertEquals(Unit.right(), deletion().mark(UID))

        listOf(phone, laptop).forEach { device ->
            assertNoWrite(device.batch(upsert(SyncContractItems.scale)), from = device)
            assertNoWrite(device.burn(epoch = 1), from = device)
        }
    }

    @Test
    fun afterTheDataIsGoneNoDeviceCanBringItBack() = contract {
        phone.commit(upsert(student), createsEpoch = true)
        laptop.commit(upsert(SyncContractItems.schoolClass))
        deletion().mark(UID)

        assertEquals(Unit.right(), deletion().deleteData(UID))

        assertEquals(JsonNull, tree())
        // Else an epoch would be refused because the acceptance went with the data, not because of the marker.
        storeAcceptance()
        listOf(phone, laptop).forEach { device ->
            assertNoWrite(device.batch(upsert(student), createsEpoch = true), from = device)
            assertNoWrite(device.burn(epoch = null), from = device)
            assertNoWrite(epochAlone, from = device)
        }
        assertEquals(setOf("meta"), tree().jsonObject.keys)
    }

    @Test
    fun anEpochAloneIsAcceptedWithoutTheMarker() = contract {
        assertEquals(PushOutcome.Committed, phone.transport.push(epochAlone))
    }

    @Test
    fun theMarkerIsSeenByEveryDeviceAndKeepsItsFirstTime() = contract {
        assertEquals(false.right(), deletion().isMarked(UID))
        assertEquals(Unit.right(), deletion().mark(UID))
        val first = marker()

        assertEquals(Unit.right(), deletion().mark(UID))

        assertEquals(first, marker())
        assertEquals(setOf("deleting"), first.jsonObject.keys)
        assertEquals(true.right(), deletion().isMarked(UID))
        assertEquals(true.right(), laptop.transport.isAccountDeleting())
    }

    @Test
    fun aMarkerWhoseAnswerIsLostCounts() = contract {
        server.loseNextAnswer()

        assertEquals(Unit.right(), deletion().mark(UID))

        assertEquals(true.right(), deletion().isMarked(UID))
    }

    @Test
    fun aMarkerWhichNeverArrivesDoesNotCount() = contract {
        phone.commit(upsert(student), createsEpoch = true)
        server.dropNextRequest()

        assertEquals(TransportError.Unreachable.left(), deletion().mark(UID))

        assertEquals(JsonNull, marker())
        phone.commit(upsert(SyncContractItems.schoolClass))
        assertEquals(Unit.right(), deletion().mark(UID))
    }

    @Test
    fun aMarkerCanArriveAfterItsFailure() = contract {
        server.holdNextRequest()
        assertEquals(TransportError.Unreachable.left(), deletion().mark(UID))
        assertEquals(false.right(), deletion().isMarked(UID))

        server.deliverHeld()

        assertEquals(true.right(), deletion().isMarked(UID))
    }

    @Test
    fun theDataStaysWithoutTheMarker() = contract {
        phone.commit(upsert(student), createsEpoch = true)
        val before = tree()

        assertEquals(TransportError.Refused.left(), deletion().deleteData(UID))

        assertEquals(before, tree())
        assertEquals(Unit.right(), deletion().mark(UID))
        assertEquals(Unit.right(), deletion().deleteData(UID))
        assertEquals(JsonNull, tree())
    }

    @Test
    fun deletingAgainAfterALostAnswerIsAccepted() = contract {
        phone.commit(upsert(student), createsEpoch = true)
        deletion().mark(UID)
        server.loseNextAnswer()

        assertEquals(TransportError.Unreachable.left(), deletion().deleteData(UID))
        assertEquals(JsonNull, tree())

        assertEquals(Unit.right(), deletion().deleteData(UID))
        assertEquals(Unit.right(), deletion().deleteData(UID))
        assertNotEquals<Any>(JsonNull, marker())
    }

    @Test
    fun aDeletionWhichNeverArrivesLeavesTheData() = contract {
        phone.commit(upsert(student), createsEpoch = true)
        deletion().mark(UID)
        val before = tree()
        server.dropNextRequest()

        assertEquals(TransportError.Unreachable.left(), deletion().deleteData(UID))

        assertEquals(before, tree())
    }

    @Test
    fun anAccountWhichNeverSyncedCanBeDeleted() = contract {
        assertEquals(Unit.right(), deletion().mark(UID))
        assertEquals(Unit.right(), deletion().deleteData(UID))
    }

    /** A mistyped address can never be confirmed. */
    @Test
    fun anUnconfirmedAddressCanBeDeleted() = contract {
        phone.commit(upsert(student), createsEpoch = true)
        val unconfirmed = deletion(FakeAccountService.signedIn(UID, emailVerified = false))

        assertEquals(TransportError.Refused.left(), unconfirmed.deleteData(UID))
        assertEquals(Unit.right(), unconfirmed.mark(UID))
        assertEquals(true.right(), unconfirmed.isMarked(UID))
        assertEquals(Unit.right(), unconfirmed.deleteData(UID))

        assertEquals(JsonNull, tree())
    }

    @Test
    fun aSecondTeacherIsUntouched() = contract {
        phone.commit(upsert(student), createsEpoch = true)
        val other = SyncTestDevice(server.transport("teacher-2", "tablet", FakeAccountService.signedIn("teacher-2")), "tablet")
        storeAcceptance("teacher-2")
        other.commit(upsert(student), createsEpoch = true)
        val before = server.read("users/teacher-2")

        deletion().mark(UID)
        deletion().deleteData(UID)

        assertEquals(before, server.read("users/teacher-2"))
        assertEquals(JsonNull, server.read("accountState/teacher-2"))
        other.commit(upsert(SyncContractItems.schoolClass))
    }

    @Test
    fun whileAnotherAccountIsSignedInNothingIsSent() = contract {
        val other = deletion(FakeAccountService.signedIn("other"))

        assertEquals(TransportError.OtherAccount.left(), other.isMarked(UID))
        assertEquals(TransportError.OtherAccount.left(), other.mark(UID))
        assertEquals(TransportError.OtherAccount.left(), other.deleteData(UID))

        assertEquals(0, server.requestCount)
    }

    @Test
    fun theTokenOfAnotherAccountIsRefused() = contract {
        phone.commit(upsert(student), createsEpoch = true)
        val before = tree()
        val forged = deletion(FakeAccountService(token = forgedToken()))

        assertEquals(TransportError.Refused.left(), forged.isMarked(UID))
        assertEquals(TransportError.Refused.left(), forged.mark(UID))
        assertEquals(JsonNull, marker())

        server.write("accountState/$UID/deleting", JsonPrimitive(1))
        assertEquals(TransportError.Refused.left(), forged.deleteData(UID))
        assertEquals(before, tree())
    }

    @Test
    fun aRefusedTokenIsRenewedOnce() = contract {
        phone.commit(upsert(student), createsEpoch = true)
        val valid = FakeAccountService.signedIn(UID).token

        fun withStaleToken() = FakeAccountService(token = forgedToken()).apply { refreshedToken = valid }

        val marking = withStaleToken()
        assertEquals(Unit.right(), deletion(marking).mark(UID))
        assertEquals(1, marking.forcedRefreshes)

        val deleting = withStaleToken()
        assertEquals(Unit.right(), deletion(deleting).deleteData(UID))
        assertEquals(1, deleting.forcedRefreshes)
        assertEquals(JsonNull, tree())
    }
}
