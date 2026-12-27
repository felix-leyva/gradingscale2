package de.felixlf.gradingscale2.entities.features.account.delete

import de.felixlf.gradingscale2.entities.features.account.common.UnfinishedDeletionCheck
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.usecases.account.GetDeletionOverviewUseCase
import de.felixlf.gradingscale2.entities.usecases.account.SignOutUseCase
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
import kotlinx.coroutines.flow.first

/** What the window has to ask now, with the data on this device counted anew. */
internal class DeletionOffers(
    private val accountService: AccountService,
    private val findUnfinishedDeletion: UnfinishedDeletionCheck,
    private val getOverview: GetDeletionOverviewUseCase,
    private val signOut: SignOutUseCase,
) {
    /** Null = nothing: no deletion is open and nobody is signed in. */
    suspend fun current(): DeleteAccountUIState? {
        val unfinished = findUnfinishedDeletion()
        val session = accountService.session.first { it != AccountSession.Restoring }
        val account = (session as? AccountSession.SignedIn)?.account
        return when {
            // Who is signed in to it proves that "already deleted" was wrong: then it is an account to delete.
            unfinished is UnfinishedDeletion.LocalData && unfinished.uid != account?.uid -> localData(unfinished.uid, session)
            unfinished is UnfinishedDeletion.SignInLost -> DeleteAccountUIState(DeleteAccountStep.SignInLost)
            account == null -> null
            unfinished is UnfinishedDeletion.Account ->
                of(account, DeleteAccountStep.Finish(unfinished.canCancel), unfinished.removesLocalData)
            else -> of(account, DeleteAccountStep.Confirm, removesLocalData = false)
        }
    }

    /** The teacher said that the account is gone, so its expired sign-in must not ask for a new one. */
    private suspend fun localData(uid: String, session: AccountSession): DeleteAccountUIState {
        val isOwnExpired = session is AccountSession.SignInExpired && session.account?.uid == uid
        if (isOwnExpired) signOut()
        return DeleteAccountUIState(
            step = DeleteAccountStep.LocalData,
            overview = getOverview(uid).getOrNull(),
            otherSession = if (isOwnExpired) null else otherSessionOf(session),
        )
    }

    private fun otherSessionOf(session: AccountSession): OtherSession? = when (session) {
        is AccountSession.SignedIn -> OtherSession.SignedIn
        is AccountSession.SignInExpired -> OtherSession.Expired
        AccountSession.Restoring, AccountSession.SignedOut -> null
    }

    private suspend fun of(account: Account, step: DeleteAccountStep, removesLocalData: Boolean): DeleteAccountUIState {
        val state = DeleteAccountUIState(step, overview = getOverview(account.uid).getOrNull(), proof = proofOf(account))
        return state.copy(removesLocalData = removesLocalData && state.canRemove)
    }

    private fun proofOf(account: Account): SignInProofKind =
        if (account.provider == AccountProvider.Google && accountService.canSignInWithGoogle) {
            SignInProofKind.Google
        } else {
            SignInProofKind.Password
        }
}
