package de.felixlf.gradingscale2.entities.features.account.common

import arrow.core.Either
import arrow.core.Option
import arrow.core.Some
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview
import de.felixlf.gradingscale2.entities.models.account.SignInProof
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
import kotlinx.coroutines.CompletableDeferred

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

    /** Holds the check until it completes, as a server without an answer. */
    var checkGate: CompletableDeferred<Unit>? = null

    /** Holds the deletion of the account. */
    var deleteGate: CompletableDeferred<Unit>? = null

    val resume = ResumeDeletionUseCase { calls += "resume" }
    val getUnfinished = GetUnfinishedDeletionUseCase {
        calls += "unfinished?"
        checkGate?.await()
        unfinished
    }
    val getOverview = GetDeletionOverviewUseCase { uid ->
        calls += "count $uid"
        overview
    }
    val delete = DeleteAccountUseCase { removes, proof ->
        calls += "delete removes=$removes proof=${proof.text()}"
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
        fun overviewOf(owner: LocalDataOwner, rubrics: Int = 3, classes: Int = 1, students: Int = 25, evaluations: Int = 0) =
            DeletionOverview(LocalDataOverview(rubrics, classes, students, evaluations, syncedUid = null), owner)
    }
}
