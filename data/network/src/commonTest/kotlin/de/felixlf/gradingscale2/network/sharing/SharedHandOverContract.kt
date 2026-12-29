package de.felixlf.gradingscale2.network.sharing

import arrow.core.getOrElse
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.sharing.AnonymousShares
import de.felixlf.gradingscale2.entities.sharing.HandOverResult
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.network.sharing.SharedContractSession.Companion.share
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** Items shared without an account move to one (#138). Run against the fake and against the emulator with the real rules. */
abstract class SharedHandOverContract {
    protected abstract suspend fun newServer(): SharedTestServer

    private fun contract(test: suspend SharedContractSession.() -> Unit) = sharedContract(::newServer, test)

    private fun SharedContractSession.anonymousShares(): AnonymousShares =
        rtdbAnonymousShares(server.client, server.databaseUrl, SharingTestAccounts.signedIn(TEACHER), SharingTestTokens(VISITOR))

    private suspend fun SharedContractSession.sharedSignedOut(): ShareId {
        allowPublish(VISITOR)
        return share().also { visitor.published(it) }.id
    }

    private suspend fun SharedContractSession.ownerOf(id: ShareId): String? {
        val lists = listOf(VISITOR, TEACHER).filter { exists("byOwner/$it/${id.value}") }
        val owner = (server.read("shared/v1/owners/${id.value}") as? JsonPrimitive)?.content
        assertEquals(listOfNotNull(owner), lists, "an item has one owner, and only the list of that one names it")
        return owner
    }

    @Test
    fun sharedSignedOut_handedOver_isListedAsWaitingAndStoppedOnAnotherDeviceOfTheAccount() = contract {
        val id = sharedSignedOut()
        val line = server.read("shared/v1/byOwner/$VISITOR/${id.value}")

        assertEquals(HandOverResult.Done.right(), anonymousShares().handOver(TEACHER))

        assertEquals(TEACHER, ownerOf(id))
        assertEquals(line, server.read("shared/v1/byOwner/$TEACHER/${id.value}"), "copied as it was, with city and time")
        assertEquals(true, exists("pending/${id.value}"), "handing over approves nothing")
        val otherDevice = device(SharingTestAccounts.signedIn(TEACHER))
        val mine = otherDevice.mine().getOrElse { error("mine: $it") }
        assertEquals(listOf(id to true), mine.map { it.id to it.waitsForReview })
        assertEquals(Unit.right(), otherDevice.remove(id))
        assertEquals(false, exists("items/${id.value}"))
    }

    @Test
    fun anOrphanStays_andTheOthersMove_alsoWithSharingSwitchedOff() = contract {
        val orphan = sharedSignedOut()
        val living = listOf(sharedSignedOut(), sharedSignedOut())
        server.write("shared/v1/items/${orphan.value}", JsonNull)
        switch("enabled", on = false)

        assertEquals(HandOverResult.Done.right(), anonymousShares().handOver(TEACHER))

        living.forEach { assertEquals(TEACHER, ownerOf(it)) }
        assertEquals(VISITOR, ownerOf(orphan))
    }

    @Test
    fun aHeldItemStaysForNow_andMovesLater() = contract {
        val held = sharedSignedOut()
        val free = sharedSignedOut()
        server.write("shared/v1/owners/${held.value}", JsonPrimitive("held $VISITOR"))
        val sut = anonymousShares()

        assertEquals(HandOverResult.Partly.right(), sut.handOver(TEACHER))
        assertEquals(TEACHER, ownerOf(free))
        assertEquals(true, exists("byOwner/$VISITOR/${held.value}"))

        server.write("shared/v1/owners/${held.value}", JsonPrimitive(VISITOR))
        assertEquals(HandOverResult.Done.right(), sut.handOver(TEACHER))
        assertEquals(TEACHER, ownerOf(held))
    }

    /** A line which does not equal its item is refused for good. It must not keep the others back. */
    @Test
    fun aRefusedLineDoesNotBlockTheOthers() = contract {
        val first = sharedSignedOut()
        val broken = sharedSignedOut()
        val last = sharedSignedOut()
        server.write("shared/v1/byOwner/$VISITOR/${broken.value}/name", JsonPrimitive("Another name"))

        assertEquals(HandOverResult.Partly.right(), anonymousShares().handOver(TEACHER))

        assertEquals(listOf(TEACHER, VISITOR, TEACHER), listOf(first, broken, last).map { ownerOf(it) })
    }

    @Test
    fun anItemRemovedBetweenTheLookAndTheRequest_doesNotStopTheOthers() = contract {
        val removed = sharedSignedOut()
        val living = sharedSignedOut()
        server.faults.beforeNextPatch = { server.write("shared/v1/items/${removed.value}", JsonNull) }

        assertEquals(HandOverResult.Done.right(), anonymousShares().handOver(TEACHER))

        assertEquals(TEACHER, ownerOf(living))
        assertEquals(VISITOR, ownerOf(removed))
    }

    @Test
    fun nothingSharedIsNothing() = contract {
        allowPublish(TEACHER)
        teacher.published(share())

        assertEquals(HandOverResult.Nothing.right(), anonymousShares().handOver(TEACHER))
    }

    @Test
    fun afterADroppedRequestOrALostAnswer_thereIsStillOneOwner_andTheNextCallFinishes() = contract {
        val id = sharedSignedOut()
        val sut = anonymousShares()

        server.faults.dropsNextPatch = true
        assertEquals(SharingError.Unreachable.left(), sut.handOver(TEACHER))
        assertEquals(VISITOR, ownerOf(id))

        server.faults.losesNextPatchAnswer = true
        assertEquals(SharingError.Unreachable.left(), sut.handOver(TEACHER))
        assertEquals(TEACHER, ownerOf(id))

        assertEquals(HandOverResult.Nothing.right(), sut.handOver(TEACHER))
    }

    /** "Not seen" must not become "nothing there": the call fails and the items stay. */
    @Test
    fun oneFailedReadFailsTheCall() = contract {
        val first = sharedSignedOut()
        sharedSignedOut()

        listOf("byOwner/", "items/${first.value}/createdAt", "owners/${first.value}").forEach { address ->
            server.faults.failsReadsOf = address

            assertEquals(SharingError.Unreachable.left(), anonymousShares().handOver(TEACHER), address)
            assertEquals(VISITOR, ownerOf(first))
        }
    }
}
