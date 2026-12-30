package de.felixlf.gradingscale2.entities.features.account.delete

import de.felixlf.gradingscale2.entities.features.account.common.UnfinishedDeletionCheck
import de.felixlf.gradingscale2.entities.features.account.panel.knownUid
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sharing.AccountShares
import de.felixlf.gradingscale2.entities.usecases.account.GetDeletionOverviewUseCase
import de.felixlf.gradingscale2.entities.usecases.account.SignOutUseCase
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** What the window has to ask now, with the data on this device counted anew. */
internal class DeletionOffers(
    private val accountService: AccountService,
    private val findUnfinishedDeletion: UnfinishedDeletionCheck,
    private val getOverview: GetDeletionOverviewUseCase,
    private val signOut: SignOutUseCase,
    private val accountShares: AccountShares,
) {
    /** Null = nothing: no deletion is open and nobody is signed in. */
    suspend fun current(): DeleteAccountUIState? {
        val unfinished = findUnfinishedDeletion(MARKER_PATIENCE)
        val session = accountService.session.first { it != AccountSession.Restoring }
        val account = (session as? AccountSession.SignedIn)?.account
        return when {
            // Who is signed in to it proves that "already deleted" was wrong: then it is an account to delete. Not if the server
            // has said that it is gone: the check has just asked again, so this sign-in could only not be ended.
            unfinished is UnfinishedDeletion.LocalData && (unfinished.uid != account?.uid || unfinished.isDeletedElsewhere) ->
                localData(unfinished, session)
            unfinished is UnfinishedDeletion.SignInLost -> DeleteAccountUIState(DeleteAccountStep.SignInLost)
            account == null -> null
            unfinished is UnfinishedDeletion.Account -> finishing(account, unfinished)
            else -> of(account, DeleteAccountStep.Confirm, removesLocalData = false)
                .copy(shares = sharesOffer(account.uid, stored = null))
        }
    }

    private suspend fun finishing(account: Account, unfinished: UnfinishedDeletion.Account): DeleteAccountUIState {
        val state = of(account, DeleteAccountStep.Finish(unfinished.canCancel), unfinished.removesLocalData)
        return if (unfinished.isSharesOpen) {
            state.copy(shares = sharesOffer(account.uid, unfinished.shares))
        } else {
            state.copy(settledShares = unfinished.shares)
        }
    }

    /** Ticked unless [stored] says keep. No answer is shown as such: it must not look like "nothing shared". */
    private suspend fun sharesOffer(uid: String, stored: SharesChoice?): SharesOffer? {
        if (!accountShares.isConfigured) return null
        val shown = withTimeoutOrNull(SHARES_PATIENCE) { accountShares.list(uid).getOrNull() }?.items
        return SharesOffer(shown, stops = stored != SharesChoice.Keep).takeUnless { shown?.isEmpty() == true }
    }

    /** The account is gone, so what is left of its sign-in must not ask for a new one. */
    private suspend fun localData(unfinished: UnfinishedDeletion.LocalData, session: AccountSession): DeleteAccountUIState {
        val uid = unfinished.uid
        val isOwn = session.knownUid == uid
        if (isOwn) signOut()
        val otherSession = if (isOwn) null else otherSessionOf(session)
        val isNewQuestion = unfinished.isDeletedElsewhere && otherSession == null
        return DeleteAccountUIState(
            step = if (isNewQuestion) DeleteAccountStep.DeletedElsewhere else DeleteAccountStep.LocalData,
            overview = getOverview(uid).getOrNull(),
            otherSession = otherSession,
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

    private companion object {
        /**
         * The window shows only a spinner while it waits, one wait after the other, so a silent server gets 8 seconds in all.
         * The list gets longer than the marker: it takes three reads, maybe on a new connection, which is too much for 3 seconds
         * on a slow mobile one. What is not known then is shown as such, and every tap which needs the server asks it again with
         * the limits of the requests.
         */
        val MARKER_PATIENCE = 3.seconds
        val SHARES_PATIENCE = 5.seconds
    }
}
