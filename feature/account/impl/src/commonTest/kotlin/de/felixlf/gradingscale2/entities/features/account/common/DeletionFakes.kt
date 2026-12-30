package de.felixlf.gradingscale2.entities.features.account.common

import arrow.core.Either
import arrow.core.Option
import arrow.core.Some
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview
import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.models.account.SignInProof
import de.felixlf.gradingscale2.entities.sharing.AccountShares
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharedByAccount
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.sync.transport.TransportError
import de.felixlf.gradingscale2.entities.usecases.account.CancelDeletionResult
import de.felixlf.gradingscale2.entities.usecases.account.CancelDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.ConfirmAccountGoneUseCase
import de.felixlf.gradingscale2.entities.usecases.account.DeleteAccountProblem
import de.felixlf.gradingscale2.entities.usecases.account.DeleteAccountUseCase
import de.felixlf.gradingscale2.entities.usecases.account.DeletionOverview
import de.felixlf.gradingscale2.entities.usecases.account.FinishLocalDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.GetDeletionOverviewUseCase
import de.felixlf.gradingscale2.entities.usecases.account.GetUnfinishedDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.LocalDataOwner
import de.felixlf.gradingscale2.entities.usecases.account.LocalDeletionResult
import de.felixlf.gradingscale2.entities.usecases.account.ResumeDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.SignOutUseCase
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlin.time.Duration

/** The use cases of a deletion with scripted answers. They write to the calls of the account too, so the order shows. */
internal class DeletionFakes(
    private val accounts: FakeAccountService,
    private val calls: MutableList<String> = accounts.calls,
) {
    var unfinished: UnfinishedDeletion? = null
    var overview: Option<DeletionOverview> = Some(overviewOf(LocalDataOwner.NoAccount))
    var deleteResult: Either<DeleteAccountProblem, Unit> = Unit.right()
    var localResult = LocalDeletionResult.Done
    var cancelResult = CancelDeletionResult.Cancelled
    var goneResult: Option<Unit> = Some(Unit)

    /** False, as in a build without sharing, until a test says otherwise. */
    var offersSharing = false

    /** What the list of the account's shares answers. */
    var shared: Either<SharingError, SharedByAccount> = sharedItems(0)

    /** Holds the list, as a server without an answer. */
    var sharesGate: CompletableDeferred<Unit>? = null

    /** What the box sent with each deletion. */
    val sentShares = mutableListOf<SharesChoice>()

    val accountShares = object : AccountShares {
        override val isConfigured: Boolean get() = offersSharing

        override suspend fun list(uid: String): Either<SharingError, SharedByAccount> {
            calls += "shares $uid"
            sharesGate?.await()
            return shared
        }

        override suspend fun stop(uid: String, id: ShareId): Either<SharingError, Unit> = error("Only the use cases stop sharing")

        override suspend fun retireSharer(uid: String): Either<SharingError, Unit> = error("Only the use cases retire a sharer")
    }

    /** How long each check may wait for the server. */
    val patiences = mutableListOf<Duration>()

    /** Holds the check until it completes, as a server without an answer. */
    var checkGate: CompletableDeferred<Unit>? = null

    /** A server without an answer: the check is given only after its patience, from what the device has stored. */
    var isServerSilent = false

    /** Holds the deletion of the account. */
    var deleteGate: CompletableDeferred<Unit>? = null

    val resume = ResumeDeletionUseCase { calls += "resume" }
    val getUnfinished = GetUnfinishedDeletionUseCase { patience ->
        calls += "unfinished?"
        patiences += patience
        checkGate?.await()
        if (isServerSilent) delay(patience)
        unfinished
    }
    val getOverview = GetDeletionOverviewUseCase { uid ->
        calls += "count $uid"
        overview
    }
    val delete = DeleteAccountUseCase { removes, shares, proof ->
        calls += "delete removes=$removes proof=${proof.text()}"
        sentShares += shares
        deleteGate?.await()
        deleteResult
    }
    val finishLocal = FinishLocalDeletionUseCase { removes ->
        calls += "local removes=$removes"
        localResult
    }
    val cancel = CancelDeletionUseCase {
        calls += "cancel"
        cancelResult
    }
    val confirmGone = ConfirmAccountGoneUseCase {
        calls += "gone"
        goneResult
    }
    val signOut = SignOutUseCase { accounts.signOut() }
    val check = UnfinishedDeletionCheck(resume, getUnfinished)

    fun server(isConfigured: Boolean) = object : AccountDeletionServer {
        override val isConfigured = isConfigured
        override suspend fun isMarked(uid: String): Either<TransportError, Boolean> = error("Only the use cases ask the server")
        override suspend fun mark(uid: String): Either<TransportError, Unit> = error("Only the use cases ask the server")
        override suspend fun deleteData(uid: String): Either<TransportError, Unit> = error("Only the use cases ask the server")
    }

    private fun SignInProof?.text() = when (this) {
        null -> "none"
        SignInProof.Google -> "google"
        is SignInProof.Password -> "password $value"
    }

    companion object {
        fun sharedItems(count: Int) = SharedByAccount(shareIds(count), persistentSetOf()).right()

        fun shareIds(count: Int) = (1..count).mapNotNull { ShareId.parseOrNull("share".padEnd(21, '-') + it) }.toImmutableSet()

        fun overviewOf(
            owner: LocalDataOwner,
            rubrics: Int = 3,
            classes: Int = 1,
            students: Int = 25,
            evaluations: Int = 0,
            ownScales: Int = 0,
        ) = DeletionOverview(LocalDataOverview(rubrics, classes, students, evaluations, syncedUid = null), ownScales, owner)
    }
}

/** An unfinished deletion of the signed-in account; without the last two, one known only from the marker. */
internal fun unfinishedAccount(
    removesLocalData: Boolean = false,
    canCancel: Boolean? = false,
    shares: SharesChoice? = null,
    isSharesOpen: Boolean = true,
) = UnfinishedDeletion.Account(removesLocalData, canCancel, shares, isSharesOpen)
