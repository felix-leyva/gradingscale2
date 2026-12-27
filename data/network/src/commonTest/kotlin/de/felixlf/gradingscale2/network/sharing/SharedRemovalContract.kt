package de.felixlf.gradingscale2.network.sharing

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.network.sharing.SharedContractSession.Companion.share
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** Stop sharing. Run against the fake and against the emulator with the real rules. */
abstract class SharedRemovalContract {
    protected abstract suspend fun newServer(): SharedTestServer

    private fun contract(test: suspend SharedContractSession.() -> Unit) = sharedContract(::newServer, test)

    private suspend fun SharedContractSession.places(id: ShareId, owner: String = TEACHER): List<String> = listOf(
        "items/${id.value}",
        "index/rubrics/${id.value}",
        "pending/${id.value}",
        "owners/${id.value}",
        "byOwner/$owner/${id.value}",
    ).filter { exists(it) }

    private suspend fun SharedContractSession.publishedByTeacher(): ShareId = share().also { teacher.published(it) }.id

    @Test
    fun aRemovedShareIsGoneEverywhereAlsoWhenRemovedTwice() = contract {
        val id = publishedByTeacher()

        assertEquals(Unit.right(), teacher.remove(id))

        assertEquals(emptyList(), places(id))
        assertEquals(SharingError.NotFound.left(), visitor.item(id))
        assertEquals(Unit.right(), teacher.remove(id))
    }

    @Test
    fun aShareWhichWaitsForReviewCanBeRemovedWithSharingSwitchedOff() = contract {
        val share = share()
        visitor.published(share)
        switch("enabled", on = false)

        assertEquals(Unit.right(), visitor.remove(share.id))
        assertEquals(emptyList(), places(share.id, owner = VISITOR))
    }

    @Test
    fun onlyTheOwnerRemoves() = contract {
        val id = publishedByTeacher()

        assertEquals(SharingError.Rejected.left(), colleague.remove(id))
        assertEquals(SharingError.Rejected.left(), visitor.remove(id))
        assertEquals(4, places(id).size)
    }

    @Test
    fun entriesLeftByARemovedItemCanStillBeDeleted() = contract {
        val id = publishedByTeacher()
        server.write("shared/v1/items/${id.value}", JsonNull)

        assertEquals(Unit.right(), teacher.remove(id))
        assertEquals(emptyList(), places(id))
    }

    @Test
    fun aLineInTheOwnListWithoutAnOwnerCanStillBeDeleted() = contract {
        val id = publishedByTeacher()
        server.write("shared/v1/items/${id.value}", JsonNull)
        server.write("shared/v1/owners/${id.value}", JsonNull)

        assertEquals(Unit.right(), teacher.remove(id))
        assertEquals(false, exists("byOwner/$TEACHER/${id.value}"))
    }

    /** The review script holds the owner while the owner of the app decides; the app keeps the line and tries later. */
    @Test
    fun aShareHeldByTheReviewScriptStaysAndTheRemovalIsRejected() = contract {
        val id = publishedByTeacher()
        server.write("shared/v1/owners/${id.value}", JsonPrimitive("held $TEACHER"))

        assertEquals(SharingError.Rejected.left(), teacher.remove(id))
        assertEquals(4, places(id).size)
    }

    @Test
    fun aRemovalWhoseAnswerIsLostCountsAsDone() = contract {
        val id = publishedByTeacher()
        server.faults.losesNextPatchAnswer = true

        assertEquals(Unit.right(), teacher.remove(id))
    }

    @Test
    fun aRemovalWhichNeverArrivesIsUnreachable() = contract {
        val id = publishedByTeacher()
        server.faults.dropsNextPatch = true

        assertEquals(SharingError.Unreachable.left(), teacher.remove(id))
        assertEquals(4, places(id).size)
    }
}
