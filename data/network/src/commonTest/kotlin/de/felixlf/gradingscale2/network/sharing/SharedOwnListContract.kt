package de.felixlf.gradingscale2.network.sharing

import arrow.core.getOrElse
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.sharing.OwnShare
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharedContent
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.network.sharing.SharedContractSession.Companion.scale
import de.felixlf.gradingscale2.network.sharing.SharedContractSession.Companion.share
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** "My shared items". Run against the fake and against the emulator with the real rules. */
abstract class SharedOwnListContract {
    protected abstract suspend fun newServer(): SharedTestServer

    private fun contract(test: suspend SharedContractSession.() -> Unit) = sharedContract(::newServer, test)

    private suspend fun SharedCatalog.listed(): List<OwnShare> = mine().getOrElse { error("mine: $it") }

    @Test
    fun theListHoldsTheOwnSharesNewestFirst() = contract {
        val older = share()
        val newer = share(content = SharedContent.Scale(scale), country = "AT")
        teacher.published(older)
        allowPublish(TEACHER)
        teacher.published(newer)
        // Both may be made within one millisecond.
        server.write("shared/v1/byOwner/$TEACHER/${older.id.value}/createdAt", JsonPrimitive(1))

        val list = teacher.listed()

        assertEquals(listOf(newer.id, older.id), list.map { it.id })
        assertEquals(listOf(SharedType.GradeScales, SharedType.Rubrics), list.map { it.type })
        assertEquals(
            OwnShare(older.id, SharedType.Rubrics, "Oral exam", "DE", "München", createdAt = 1, waitsForReview = false),
            list.last(),
        )
        assertEquals(emptyList(), colleague.listed())
    }

    @Test
    fun anAnonymousShareWaitsForReviewUntilItIsListed() = contract {
        val share = share()
        visitor.published(share)
        assertEquals(listOf(true), visitor.listed().map { it.waitsForReview })

        server.write("shared/v1/items/${share.id.value}/listed", JsonPrimitive(true))

        assertEquals(listOf(false), visitor.listed().map { it.waitsForReview })
    }

    @Test
    fun aShareWhoseItemIsGoneIsLeftOut() = contract {
        val gone = share()
        val kept = share()
        teacher.published(gone)
        allowPublish(TEACHER)
        teacher.published(kept)
        server.write("shared/v1/items/${gone.id.value}", JsonNull)

        assertEquals(listOf(kept.id), teacher.listed().map { it.id })
        // Only hidden: a list must not delete anything.
        assertEquals(true, exists("byOwner/$TEACHER/${gone.id.value}"))
    }

    @Test
    fun aRemovedShareLeavesTheList() = contract {
        val share = share()
        teacher.published(share)
        teacher.remove(share.id)

        assertEquals(persistentListOf<OwnShare>().right(), teacher.mine())
    }

    @Test
    fun nothingSharedIsAnEmptyList() = contract {
        assertEquals(emptyList(), visitor.listed())
        assertEquals(emptyList(), device(SharingTestAccounts.signedOut(), SharingTestTokens(VISITOR, hasToken = false)).listed())
    }

    @Test
    fun aListWithAnItemWhichCannotBeAskedFails_insteadOfLosingItsLine() = contract {
        val share = share()
        teacher.published(share)
        server.faults.failsReadsOf = "items/${share.id.value}/listed"

        assertEquals(SharingError.Unreachable.left(), teacher.mine())
    }

    @Test
    fun anAnswerWhichSaysNeitherListedNorGoneIsUnreadable() = contract {
        val share = share()
        teacher.published(share)
        server.write("shared/v1/items/${share.id.value}/listed", JsonPrimitive("yes"))

        assertEquals(SharingError.Unreadable.left(), teacher.mine())
    }

    @Test
    fun theListNeedsAConnectionAndAWorkingSignIn() = contract {
        teacher.published(share())
        assertEquals(SharingError.SignInNeeded.left(), device(SharingTestAccounts.expired()).mine())

        server.faults.isOffline = true

        assertEquals(SharingError.Unreachable.left(), teacher.mine())
    }
}
