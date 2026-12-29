package de.felixlf.gradingscale2.entities.usecases.sharing

import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.repositories.retryTransientErrors
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.sync.device.AppVisibility
import de.felixlf.gradingscale2.entities.sync.device.ConnectionReturns
import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart

/**
 * The hand-over is due while the stored owner of the data is the signed-in account: the owner is written with the teacher's
 * answer to "what about the data on this device", so before it, and after "go back", nothing is given away. Once per sign-in;
 * after a failure again when a network is back or the app is shown again, without a timer.
 */
internal class HandOverSharesUseCaseImpl(
    private val availability: SharingAvailability,
    private val accounts: AccountService,
    private val feed: SyncFeed,
    private val connection: ConnectionReturns,
    private val visibility: AppVisibility,
    private val step: HandOverStep,
) : HandOverSharesUseCase {
    /** The account for which nothing is left to do, kept while it stays signed in. */
    private var settledUid: String? = null

    override suspend fun invoke() {
        if (!availability.isAvailable) return
        dueAccounts().collectLatest { uid -> if (uid != null && uid != settledUid) handOver(uid) }
    }

    private fun dueAccounts(): Flow<String?> = combine(
        accounts.session.onEach(::forgetAfterSignIn),
        feed.owner().retryTransientErrors("SyncOwner").map { it.uid },
    ) { session, owner -> session.keptUid?.takeIf { it == owner } }.distinctUntilChanged()

    /** Signed out, another account or an expired sign-in: the next sign-in looks again. */
    private fun forgetAfterSignIn(session: AccountSession) {
        if ((session as? AccountSession.SignedIn)?.account?.uid != settledUid) settledUid = null
    }

    private suspend fun handOver(uid: String) {
        occasions().onStart { emit(Unit) }.conflate().first {
            val isDone = step.run(uid)
            // A step runs to its end, also after its session ended: nothing may then stay settled for the next sign-in.
            if (isDone && accounts.session.value.keptUid == uid) settledUid = uid
            isDone
        }
    }

    /** Only changes: an app which is visible already is no new occasion. */
    private fun occasions(): Flow<Unit> =
        merge(connection.signals(), visibility.isVisible.drop(1).filter { it }.map { })
}
