package de.felixlf.gradingscale2.network.sharing

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sharing.AccountShares
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedByAccount
import de.felixlf.gradingscale2.entities.sharing.SharerCode
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.network.sharing.SharedContractSession.Companion.share
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** The shares of an account that is deleted (#138). Run against the fake and against the emulator with the real rules. */
abstract class AccountSharesContract {
    protected abstract suspend fun newServer(): SharedTestServer

    private fun contract(test: suspend SharedContractSession.() -> Unit) = sharedContract(::newServer, test)

    private fun SharedContractSession.shares(accounts: AccountService = SharingTestAccounts.signedIn(TEACHER)): AccountShares =
        rtdbAccountShares(server.client, server.databaseUrl, accounts)

    private suspend fun SharedContractSession.publishedByTeacher(): ShareId {
        allowPublish(TEACHER)
        return share().also { teacher.published(it) }.id
    }

    private suspend fun SharedContractSession.places(id: ShareId): List<String> = listOf(
        "items/${id.value}",
        "index/rubrics/${id.value}",
        "owners/${id.value}",
        "byOwner/$TEACHER/${id.value}",
    ).filter { exists(it) }

    private fun byAccount(items: Set<ShareId> = emptySet(), leftovers: Set<ShareId> = emptySet()) =
        SharedByAccount(items.toImmutableSet(), leftovers.toImmutableSet()).right()

    @Test
    fun itemsAndLeftoversOfTheAccountAreListed_notThoseOfAnotherOwner() = contract {
        val first = publishedByTeacher()
        val second = publishedByTeacher()
        val removedByAdmin = publishedByTeacher()
        server.write("shared/v1/items/${removedByAdmin.value}", JsonNull)
        val anonymous = share()
        visitor.published(anonymous)
        colleague.published(share())

        assertEquals(byAccount(setOf(first, second), leftovers = setOf(removedByAdmin)), shares().list(TEACHER))
    }

    @Test
    fun nothingSharedIsAnEmptyList() = contract {
        assertEquals(SharedByAccount(persistentSetOf(), persistentSetOf()).right(), shares().list(TEACHER))
    }

    @Test
    fun itemsAndLeftoversStop_alsoWithSharingSwitchedOff_andAgain() = contract {
        val id = publishedByTeacher()
        val removedByAdmin = publishedByTeacher()
        server.write("shared/v1/items/${removedByAdmin.value}", JsonNull)
        val anonymous = share()
        visitor.published(anonymous)
        switch("enabled", on = false)
        val sut = shares()

        assertEquals(Unit.right(), sut.stop(TEACHER, id))
        assertEquals(Unit.right(), sut.stop(TEACHER, removedByAdmin))
        assertEquals(Unit.right(), sut.stop(TEACHER, id))

        assertEquals(emptyList(), places(id) + places(removedByAdmin))
        assertEquals(byAccount(), sut.list(TEACHER))
        assertEquals(true, exists("items/${anonymous.id.value}"))
    }

    /** The order of a deletion: after the marker nothing new is published, and what is there can still be taken offline. */
    @Test
    fun afterTheDeletionMarkerTheSharesStillStop_alsoWithAnUnconfirmedAddress() = contract {
        listOf(true, false).forEach { isConfirmed ->
            val id = publishedByTeacher()
            server.write("accountState/$TEACHER/deleting", JsonPrimitive(1))
            val sut = shares(SharingTestAccounts.signedIn(TEACHER, isConfirmed))

            assertEquals(byAccount(setOf(id)), sut.list(TEACHER), "confirmed=$isConfirmed")
            assertEquals(Unit.right(), sut.stop(TEACHER, id), "confirmed=$isConfirmed")

            assertEquals(emptyList(), places(id))
            server.write("accountState/$TEACHER/deleting", JsonNull)
        }
    }

    @Test
    fun aHeldItemIsStillCounted_andItsStopIsRejected() = contract {
        val id = publishedByTeacher()
        server.write("shared/v1/owners/${id.value}", JsonPrimitive("held $TEACHER"))

        assertEquals(byAccount(setOf(id)), shares().list(TEACHER))
        assertEquals(SharingError.Rejected.left(), shares().stop(TEACHER, id))
        assertEquals(4, places(id).size)
    }

    @Test
    fun aStopWhoseAnswerIsLostCountsAsDone_andOneWhichNeverArrivesDoesNot() = contract {
        val id = publishedByTeacher()
        server.faults.dropsNextPatch = true
        assertEquals(SharingError.Unreachable.left(), shares().stop(TEACHER, id))
        assertEquals(4, places(id).size)

        server.faults.losesNextPatchAnswer = true
        assertEquals(Unit.right(), shares().stop(TEACHER, id))
        assertEquals(emptyList(), places(id))
    }

    /** "Not seen" must not become "nothing there". */
    @Test
    fun oneFailedReadFailsTheList() = contract {
        val first = publishedByTeacher()
        publishedByTeacher()

        listOf("byOwner/", "items/${first.value}/createdAt").forEach { address ->
            server.faults.failsReadsOf = address

            assertEquals(SharingError.Unreachable.left(), shares().list(TEACHER), address)
        }
    }

    private suspend fun SharedContractSession.markDeleted() = server.write("accountState/$TEACHER/deleting", JsonPrimitive(1))

    /** What is left of who [uid] shared as; `retired` is the end of the code. */
    private suspend fun SharedContractSession.sharer(uid: String, code: SharerCode): List<JsonElement> =
        listOf("publishers/$uid", "terms/$uid/v", "publisherUids/${code.value}").map { server.read("shared/v1/$it") }

    private val retired = listOf(JsonNull, JsonNull, JsonPrimitive("retired"))

    @Test
    fun afterTheMarkerTheSharerIsRetired_andAgain_whileItemsAndOthersStay() = contract {
        val id = publishedByTeacher()
        colleague.published(share())
        val code = checkNotNull(codeOf(TEACHER))
        val other = checkNotNull(codeOf(COLLEAGUE))
        markDeleted()

        assertEquals(Unit.right(), shares().retireSharer(TEACHER))
        assertEquals(Unit.right(), shares().retireSharer(TEACHER))

        assertEquals(retired, sharer(TEACHER, code))
        assertEquals(listOf(other.value, "1", COLLEAGUE), sharer(COLLEAGUE, other).map { it.jsonPrimitive.content })
        assertEquals(code, visitor.item(id).getOrNull()?.by)
    }

    @Test
    fun anAccountWhichNeverSharedHasNothingToRetire() = contract {
        markDeleted()

        assertEquals(Unit.right(), shares().retireSharer(TEACHER))
    }

    @Test
    fun withoutTheMarkerNothingIsRetired() = contract {
        publishedByTeacher()
        val code = checkNotNull(codeOf(TEACHER))

        assertEquals(SharingError.Rejected.left(), shares().retireSharer(TEACHER))

        assertEquals(listOf(code.value, "1", TEACHER), sharer(TEACHER, code).map { it.jsonPrimitive.content })
    }

    @Test
    fun aRetirementWhoseAnswerIsLostCountsAsDone_andOneWhichNeverArrivesDoesNot() = contract {
        publishedByTeacher()
        val code = checkNotNull(codeOf(TEACHER))
        markDeleted()
        server.faults.dropsNextPatch = true
        assertEquals(SharingError.Unreachable.left(), shares().retireSharer(TEACHER))
        assertEquals(code, codeOf(TEACHER))

        server.faults.losesNextPatchAnswer = true
        assertEquals(Unit.right(), shares().retireSharer(TEACHER))
        assertEquals(retired, sharer(TEACHER, code))
    }

    @Test
    fun aRetirementByAnotherDeviceMeanwhileCountsAsDone() = contract {
        publishedByTeacher()
        val code = checkNotNull(codeOf(TEACHER))
        markDeleted()
        server.faults.beforeNextPatch = { shares().retireSharer(TEACHER) }

        assertEquals(Unit.right(), shares().retireSharer(TEACHER))

        assertEquals(retired, sharer(TEACHER, code))
    }

    /** A code that could not be read must not pass for "never shared", or it would stay claimable. */
    @Test
    fun aFailedReadOfTheCodeRetiresNothing() = contract {
        publishedByTeacher()
        val code = checkNotNull(codeOf(TEACHER))
        markDeleted()
        server.faults.failsReadsOf = "publishers/"

        assertEquals(SharingError.Unreachable.left(), shares().retireSharer(TEACHER))

        assertEquals(listOf(code.value, "1", TEACHER), sharer(TEACHER, code).map { it.jsonPrimitive.content })
    }

    @Test
    fun offlineNothingIsRetired() = contract {
        server.faults.isOffline = true

        assertEquals(SharingError.Unreachable.left(), shares().retireSharer(TEACHER))
    }
}
