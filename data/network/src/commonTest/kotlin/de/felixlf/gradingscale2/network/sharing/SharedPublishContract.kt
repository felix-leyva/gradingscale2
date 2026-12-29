package de.felixlf.gradingscale2.network.sharing

import arrow.core.getOrElse
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.sharing.PublishedShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedContent
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.entities.sharing.SharingRules
import de.felixlf.gradingscale2.network.sharing.SharedContractSession.Companion.scale
import de.felixlf.gradingscale2.network.sharing.SharedContractSession.Companion.share
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Publishing, finding and reading. Run against the fake and against the emulator with the real rules. */
abstract class SharedPublishContract {
    protected abstract suspend fun newServer(): SharedTestServer

    private fun contract(test: suspend SharedContractSession.() -> Unit) = sharedContract(::newServer, test)

    private suspend fun SharedContractSession.found(type: SharedType, country: String = "DE") =
        visitor.search(type, country).getOrElse { error("search: $it") }.map { it.id }

    private suspend fun SharedContractSession.read(id: ShareId) = visitor.item(id).getOrElse { error("item: $it") }

    @Test
    fun aConfirmedAccountPublishesARubricWhichOthersFindAndRead() = contract {
        val share = share()

        assertEquals(PublishedShare(share.id, waitsForReview = false), teacher.published(share))

        val item = read(share.id)
        assertEquals(share.content, item.content)
        assertEquals(share.meta, item.meta)
        assertTrue(item.listed)
        val entry = visitor.search(SharedType.Rubrics, "DE").getOrElse { error("$it") }.single()
        assertEquals(share.id, entry.id)
        assertEquals("munchen", entry.cityKey)
        assertEquals(1, entry.count)
        assertEquals(item.createdAt, entry.createdAt)
        assertTrue(exists("byOwner/$TEACHER/${share.id.value}"))
    }

    @Test
    fun aScaleAndARubricWithoutDescriptorsReadBackTheSame() = contract {
        val scaleShare = share(content = SharedContent.Scale(scale))
        val bare = share(
            content = SharedContent.RubricWithScale(SharedContractSession.rubric.copy(descriptors = persistentListOf()), scale),
        )

        teacher.published(scaleShare)
        colleague.published(bare)

        assertEquals(scaleShare.content, read(scaleShare.id).content)
        assertEquals(bare.content, read(bare.id).content)
        assertEquals(listOf(scaleShare.id), found(SharedType.GradeScales))
        assertEquals(listOf(bare.id), found(SharedType.Rubrics))
    }

    @Test
    fun aSearchHoldsOneCountryNewestFirst() = contract {
        val first = share()
        val elsewhere = share(country = "AT")
        val last = share()
        teacher.published(first)
        colleague.published(elsewhere)
        allowPublish(TEACHER)
        teacher.published(last)

        assertEquals(listOf(last.id, first.id), found(SharedType.Rubrics))
        assertEquals(listOf(elsewhere.id), found(SharedType.Rubrics, "AT"))
        assertEquals(emptyList(), found(SharedType.Rubrics, "CH"))
    }

    @Test
    fun anAnonymousShareWaitsForReviewAndIsNotFound() = contract {
        val share = share()

        assertEquals(PublishedShare(share.id, waitsForReview = true), visitor.published(share))

        assertEquals(emptyList(), found(SharedType.Rubrics))
        assertEquals(false, read(share.id).listed)
        assertTrue(exists("pending/${share.id.value}"))
        assertEquals(JsonPrimitive(VISITOR), server.read("shared/v1/owners/${share.id.value}"))
    }

    @Test
    fun anAccountWithAnUnconfirmedAddressIsFoundAtOnce() = contract {
        val share = share()

        val published = device(SharingTestAccounts.signedIn(TEACHER, isConfirmed = false)).published(share)

        assertEquals(PublishedShare(share.id, waitsForReview = false), published)
        assertEquals(listOf(share.id), found(SharedType.Rubrics))
        assertTrue(read(share.id).listed)
        assertEquals(false, exists("pending/${share.id.value}"))
    }

    @Test
    fun aTokenWhichDoesNotSayConfirmedYetIsNotRenewed() = contract {
        val accounts = SharingTestAccounts(SharingTestAccounts.session(TEACHER, isConfirmed = true)) {
            SharingTestAccounts.token(TEACHER, emailVerified = false)
        }

        assertEquals(false, device(accounts).published(share()).waitsForReview)
        assertEquals(0, accounts.forcedRefreshes)
    }

    @Test
    fun aSecondShareWithinHalfAMinuteIsTooSoon() = contract {
        val first = share()
        teacher.published(first)
        val second = share()

        assertEquals(SharingError.TooSoon.left(), teacher.publish(second))
        // Another device of the same account, or the app after a restart, sees it in the owner's list.
        assertEquals(SharingError.TooSoon.left(), device(SharingTestAccounts.signedIn(TEACHER)).publish(second))
        assertEquals(false, exists("items/${second.id.value}"))
    }

    @Test
    fun removingAShareDoesNotLiftTheLimit() = contract {
        val first = share()
        teacher.published(first)
        assertEquals(Unit.right(), teacher.remove(first.id))

        assertEquals(SharingError.TooSoon.left(), teacher.publish(share()))
    }

    @Test
    fun publishingTheSameShareAgainSucceedsAndChangesNothing() = contract {
        val share = share()
        teacher.published(share)
        val createdAt = read(share.id).createdAt

        assertEquals(PublishedShare(share.id, waitsForReview = false), teacher.published(share))
        assertEquals(createdAt, read(share.id).createdAt)
    }

    @Test
    fun aPublishWhoseAnswerIsLostCountsAsPublished() = contract {
        val share = share()
        server.faults.losesNextPatchAnswer = true

        assertEquals(PublishedShare(share.id, waitsForReview = false), teacher.published(share))
    }

    @Test
    fun aPublishWhichNeverArrivesIsUnreachableAndCanBeRepeated() = contract {
        val share = share()
        server.faults.dropsNextPatch = true

        assertEquals(SharingError.Unreachable.left(), teacher.publish(share))
        assertEquals(false, exists("items/${share.id.value}"))
        teacher.published(share)
    }

    @Test
    fun aRetryAfterALostAnswerTellsHowTheStoredItemIs() = contract {
        val share = share()
        visitor.published(share)
        // Handed over at sign-in: the account owns it now, and it still waits for review.
        server.write("shared/v1/owners/${share.id.value}", JsonPrimitive(TEACHER))

        assertEquals(PublishedShare(share.id, waitsForReview = true), teacher.published(share))
    }

    @Test
    fun anotherOwnersIdIsRejected() = contract {
        val share = share()
        teacher.published(share)

        assertEquals(SharingError.Rejected.left(), colleague.publish(share))
    }

    @Test
    fun anIdWhoseItemIsGoneIsNotReportedAsPublished() = contract {
        val share = share()
        teacher.published(share)
        server.write("shared/v1/items/${share.id.value}", JsonNull)

        val result = device(SharingTestAccounts.signedIn(TEACHER)).publish(share)

        assertTrue(result.isLeft(), "$result")
        assertEquals(false, exists("items/${share.id.value}"))
    }

    @Test
    fun aBannedUidCannotPublishButOthersCan() = contract {
        server.write("banned/$TEACHER", JsonPrimitive(true))
        val share = share()

        assertEquals(SharingError.Rejected.left(), teacher.publish(share))
        assertEquals(false, exists("items/${share.id.value}"))
        colleague.published(share())
    }

    @Test
    fun aBannedUidCanStillStopSharing() = contract {
        val earlier = share()
        teacher.published(earlier)
        server.write("banned/$TEACHER", JsonPrimitive(true))

        assertEquals(Unit.right(), teacher.remove(earlier.id))
    }

    @Test
    fun switchedOffForEveryone() = contract {
        switch("enabled", on = false)

        assertEquals(SharingError.Disabled.left(), teacher.publish(share()))
        assertEquals(SharingError.Disabled.left(), visitor.publish(share()))
    }

    @Test
    fun switchedOffForAnonymousSessionsOnly() = contract {
        switch("anonymousEnabled", on = false)

        assertEquals(SharingError.Disabled.left(), visitor.publish(share()))
        device(SharingTestAccounts.signedIn(COLLEAGUE, isConfirmed = false)).published(share())
        teacher.published(share())
    }

    @Test
    fun anExpiredSignInNeverSharesAsAnonymousButStillReads() = contract {
        val share = share()
        teacher.published(share)
        val expired = device(SharingTestAccounts.expired())

        assertEquals(SharingError.SignInNeeded.left(), expired.publish(share()))
        assertEquals(SharingError.SignInNeeded.left(), expired.remove(share.id))
        assertEquals(share.content, expired.item(share.id).getOrElse { error("$it") }.content)
    }

    @Test
    fun theAnonymousSessionIsCreatedIfThereIsNone() = contract {
        val tokens = SharingTestTokens(VISITOR, hasToken = false)

        device(SharingTestAccounts.signedOut(), tokens).published(share())

        assertEquals(1, tokens.refreshes)
    }

    @Test
    fun anItemWhichIsNotThereIsNotFound() = contract {
        assertEquals(SharingError.NotFound.left(), visitor.item(ShareId.random()))
    }

    @Test
    fun anItemOfANewerAppSaysSo() = contract {
        val share = share()
        teacher.published(share)
        server.write("shared/v1/items/${share.id.value}/v", JsonPrimitive(2))

        assertEquals(SharingError.NewerApp.left(), visitor.item(share.id))
    }

    @Test
    fun theFirstPublishClaimsACodeWhichTheLaterOnesUse() = contract {
        val first = share()
        val second = share()
        teacher.published(first)
        val code = checkNotNull(codeOf(TEACHER))
        allowPublish(TEACHER)
        device(SharingTestAccounts.signedIn(TEACHER)).published(second)

        assertEquals(code, codeOf(TEACHER))
        assertEquals(JsonPrimitive(TEACHER), server.read("shared/v1/publisherUids/${code.value}"))
        assertEquals(listOf(code, code), listOf(first, second).map { read(it.id).by })
        val entries = visitor.search(SharedType.Rubrics, "DE").getOrElse { error("$it") }
        assertEquals(listOf(code, code), entries.map { it.by })
        assertEquals(JsonPrimitive(1), server.read("shared/v1/terms/$TEACHER/v"))
    }

    @Test
    fun theAnonymousSessionAndAnAccountHaveDifferentCodes() = contract {
        val anonymous = share()
        visitor.published(anonymous)
        teacher.published(share())

        assertEquals(codeOf(VISITOR), read(anonymous.id).by)
        assertNotNull(codeOf(TEACHER))
        assertNotEquals(codeOf(VISITOR), codeOf(TEACHER))
    }

    @Test
    fun aFirstPublishWhoseAnswerIsLostKeepsItsCode() = contract {
        val share = share()
        server.faults.losesNextPatchAnswer = true
        teacher.published(share)
        val code = checkNotNull(codeOf(TEACHER))

        teacher.published(share)

        assertEquals(code, codeOf(TEACHER))
        assertEquals(code, read(share.id).by)
    }

    /** Of two first publishes at once one is refused as a whole; its retry finds the code. */
    @Test
    fun aCodeClaimedMeanwhileByAnotherDeviceIsUsedByTheRetry() = contract {
        val late = share()
        server.faults.beforeNextPatch = { device(SharingTestAccounts.signedIn(TEACHER)).published(share()) }

        assertEquals(SharingError.TooSoon.left(), teacher.publish(late))
        val code = checkNotNull(codeOf(TEACHER))
        assertEquals(false, exists("items/${late.id.value}"))
        allowPublish(TEACHER)
        teacher.published(late)

        assertEquals(code, read(late.id).by)
    }

    @Test
    fun rulesThisBuildCannotShowNeedANewerApp() = contract {
        demandRules(JsonPrimitive(SharingRules.VERSION + 1))
        val share = share()

        assertEquals(SharingError.NewerApp.left(), teacher.publish(share))

        assertNothingStoredOf(share.id)
        demandRules(JsonPrimitive(SharingRules.VERSION))
        teacher.published(share)
    }

    @Test
    fun aDemandWhichIsNoVersionIsAsGoodAsSwitchedOff() = contract {
        listOf(
            JsonPrimitive("1"),
            JsonPrimitive(1.5),
            JsonPrimitive(0),
            JsonPrimitive(true),
            JsonObject(mapOf("v" to JsonPrimitive(1))),
        ).forEach {
            demandRules(it)
            val share = share()

            assertEquals(SharingError.Disabled.left(), teacher.publish(share), "$it")

            assertNothingStoredOf(share.id)
        }
    }

    private suspend fun SharedContractSession.assertNothingStoredOf(id: ShareId) {
        val stored = listOf("items/${id.value}", "publishers/$TEACHER", "terms/$TEACHER", "rate/$TEACHER").filter { exists(it) }
        assertEquals(emptyList(), stored)
    }

    @Test
    fun withoutANetworkEverythingIsUnreachable() = contract {
        server.faults.isOffline = true

        assertEquals(SharingError.Unreachable.left(), teacher.publish(share()))
        assertEquals(SharingError.Unreachable.left(), teacher.remove(ShareId.random()))
        assertEquals(SharingError.Unreachable.left(), visitor.search(SharedType.Rubrics, "DE"))
        assertEquals(SharingError.Unreachable.left(), visitor.item(ShareId.random()))
    }
}
