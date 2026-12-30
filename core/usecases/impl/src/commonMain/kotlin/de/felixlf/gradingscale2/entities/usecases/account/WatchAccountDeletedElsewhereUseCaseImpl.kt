package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.daos.getOpenDeletion
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.minutes

private val ASK_AGAIN_AFTER = 1.minutes

internal class WatchAccountDeletedElsewhereUseCaseImpl(
    private val sync: SyncService,
    private val accounts: AccountService,
    private val question: DeletedElsewhereQuestion,
    private val askWhetherGone: AskWhetherAccountIsGoneUseCase,
    private val deletionDao: AccountDeletionDao,
    private val localData: LocalDataDao,
) : WatchAccountDeletedElsewhereUseCase {
    override fun invoke(): Flow<Unit> = channelFlow {
        launch { withdrawAfterSignIn() }
        // The first value is what an earlier start has left; it is read before anything new can be stored.
        val questions = openDeletion().map { it?.questionUid }.distinctUntilChanged()
        val isWatching = CompletableDeferred<Unit>()
        launch {
            questions.collect { uid -> if (!isWatching.complete(Unit) && uid != null) send(Unit) }
        }
        isWatching.await()
        askWhileInDoubt()
    }

    private fun openDeletion(): Flow<PendingAccountDeletion?> = deletionDao.getOpenDeletion(localData).catch { emit(null) }

    /** Whoever can sign in has an account, whatever was proven before. */
    private suspend fun withdrawAfterSignIn() {
        var previous: AccountSession = AccountSession.Restoring
        accounts.session.collect { session ->
            val uid = session.signedInUid
            val isNewSignIn = uid != null && previous != AccountSession.Restoring && previous.signedInUid != uid
            previous = session
            if (isNewSignIn) question.withdraw(uid)
        }
    }

    /** One question at a time, and at most one a minute while nothing changes. The sign-out in it must not cut it off. */
    private suspend fun askWhileInDoubt(): Nothing {
        val doubts = combine(sync.status.map { it.phase }, accounts.session, openDeletion(), ::doubtOf).distinctUntilChanged()
        while (true) {
            val doubt = doubts.filterNotNull().first()
            askWhetherGone()
            withTimeoutOrNull(ASK_AGAIN_AFTER) { doubts.first { it != doubt } }
        }
    }

    /**
     * What there is to ask, or null. The two pauses are the hints that the account may be gone. A stored question beside a
     * sign-in of its account means that the sign-out has not worked, or that the question is wrong.
     */
    private fun doubtOf(phase: SyncPhase, session: AccountSession, open: PendingAccountDeletion?): Doubt? = when {
        session.knownUid == null -> null
        open != null -> Doubt(phase, session).takeIf { open.questionUid != null && open.questionUid == session.signedInUid }
        phase is SyncPhase.Paused && phase.reason in HINTS -> Doubt(phase, session)
        else -> null
    }

    private data class Doubt(private val phase: SyncPhase, private val session: AccountSession)

    private val PendingAccountDeletion.questionUid: String? get() = uid.takeIf { isDeletedElsewhere }

    private companion object {
        val HINTS = setOf(SyncPause.ACCOUNT_DELETED, SyncPause.SIGN_IN_EXPIRED)
    }
}
