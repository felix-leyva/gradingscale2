package de.felixlf.gradingscale2.entities.usecases.account

import arrow.core.Either
import arrow.core.left
import arrow.core.raise.either
import arrow.core.raise.ensure
import arrow.core.right
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.ServerCopy
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncService
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

private val LONGEST_WAIT_FOR_SENDING = 10.seconds

/**
 * Signs out before it removes: the sign-out can fail, and then nothing may be missing. A stop in between ends like "keep",
 * and the teacher can choose again after the next sign-in.
 *
 * So the server is asked before the sign-out, while there is a token. An account that is deleted in the seconds between that
 * answer and the removal is not noticed.
 */
internal class SignOutOfDeviceUseCaseImpl(
    private val sync: SyncService,
    private val signOut: SignOutUseCase,
    private val accounts: AccountService,
    private val removal: SignOutRemoval,
) : SignOutOfDeviceUseCase {
    override suspend fun invoke(data: SignOutData): Either<SignOutProblem, SignOutResult> = withContext(NonCancellable) {
        sendWaitingChanges()
        when (data) {
            SignOutData.Keep -> signOutOfDevice().map { SignOutResult.Done }
            is SignOutData.Remove -> signOutAndRemove(data.accepted)
        }
    }

    /** Waits only while something is on its way: offline or in a pause nothing would arrive. */
    private suspend fun sendWaitingChanges() {
        sync.syncNow()
        withTimeoutOrNull(LONGEST_WAIT_FOR_SENDING) {
            sync.status.first { it.phase != SyncPhase.Syncing || it.waitingChanges == 0 }
        }
    }

    private suspend fun signOutAndRemove(accepted: SignOutLoss): Either<SignOutProblem, SignOutResult> = either {
        // Read before the sign-out, which forgets it
        val uid = accounts.session.value.knownUid
        // Nothing will be removed then, so there is nothing to agree to
        if (uid == null || !removal.isAllowedFor(uid).bind()) {
            signOutOfDevice().bind()
            return@either SignOutResult.DataKept
        }
        val isServerUnchecked = isServerUnchecked().bind()
        val loss = removal.localLoss().bind().copy(isServerUnchecked = isServerUnchecked)
        ensure(loss.isWithin(accepted)) { SignOutProblem.MayLose(loss) }
        signOutOfDevice().bind()
        removal.remove(uid, accepted)
    }

    private suspend fun isServerUnchecked(): Either<SignOutProblem, Boolean> = when (sync.checkServerCopy()) {
        ServerCopy.Present -> false.right()
        ServerCopy.Unknown -> true.right()
        ServerCopy.AccountDeleted -> SignOutProblem.AccountDeleted.left()
        ServerCopy.Missing -> SignOutProblem.NotOnServer.left()
    }

    private suspend fun signOutOfDevice(): Either<SignOutProblem, Unit> =
        sync.withoutDeviceEntry { signOut() }.mapLeft { SignOutProblem.NotSignedOut(it) }
}
