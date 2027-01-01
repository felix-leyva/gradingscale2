package de.felixlf.gradingscale2.sync.setup

import arrow.core.getOrElse
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.sync.store.SyncFeed
import de.felixlf.gradingscale2.sync.EmailConfirmation
import de.felixlf.gradingscale2.sync.attempt
import de.felixlf.gradingscale2.sync.withoutStrayCancellation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration.Companion.seconds

private val RESTART_AFTER = 30.seconds

private val TRY_LATER = SyncSetupState.NotNow(SetupObstacle.TryLater)

/**
 * Follows the deletion record, the owner in the database and the sign-in, as the sync service does, and never calls it: the
 * take-over commits the owner, and that starts sync. Answers and automatic take-overs share one [Mutex].
 */
internal class SyncSetupImpl(
    private val accounts: AccountService,
    private val feed: SyncFeed,
    private val deletion: DeletionWatch,
    private val confirmation: EmailConfirmation,
    private val waits: SetupWaits,
    private val setup: SetupRun,
    private val otherData: OtherData,
    private val look: AccountLook,
    private val firstSync: FirstSyncWatch,
    private val scope: CoroutineScope,
) : SyncSetup {
    private val mutableState = MutableStateFlow<SyncSetupState>(SyncSetupState.Off)
    private val current = MutableStateFlow<SetupEpisode?>(null)
    private val mutex = Mutex()

    /** Lazy, because a job can be started only once, by whichever thread. */
    private val job = scope.launch(start = CoroutineStart.LAZY) {
        launch { deletion.keepWatching() }
        keepFollowing()
    }

    override val state: StateFlow<SyncSetupState> = mutableState.asStateFlow()

    override fun start() {
        job.start()
    }

    override fun retry() = waits.retry()

    override suspend fun combine(question: SyncSetupQuestion.BothHaveData): SyncSetupAnswer =
        answer(question.accountUid, TakeOverChoice.Combine(question))

    override suspend fun useAccountData(question: SyncSetupQuestion.BothHaveData): SyncSetupAnswer =
        answer(question.accountUid, TakeOverChoice.UseAccountData(question))

    override suspend fun replaceOtherData(question: SyncSetupQuestion.DataOfOtherAccount): SyncSetupAnswer =
        answer(question.accountUid, TakeOverChoice.ReplaceOtherData(question))

    override suspend fun acceptTerms(question: SyncSetupQuestion.AcceptTerms): SyncSetupAnswer =
        answer(question.accountUid, TakeOverChoice.AcceptTerms(question))

    /** Whatever throws here is a bug, and the first sign-in goes on after a wait. */
    private suspend fun keepFollowing() {
        while (true) {
            attempt("The first sign-in") { follow() }
            delay(RESTART_AFTER)
        }
    }

    private suspend fun follow() = combine(
        deletion.isPending,
        feed.owner().withoutStrayCancellation(),
        accounts.session,
        SetupSignIn::of,
    )
        .distinctUntilChanged()
        .collectLatest { signIn ->
            val episode = SetupEpisode(signIn)
            current.value = episode
            live(episode)
        }

    private suspend fun live(episode: SetupEpisode) {
        when (val situation = episode.signIn.situation) {
            SetupSituation.Off -> show(episode, SyncSetupState.Off)
            is SetupSituation.Blocked -> show(episode, SyncSetupState.NotNow(SetupObstacle.Paused(situation.reason)))
            SetupSituation.WaitsForEmail -> {
                show(episode, SyncSetupState.WaitsForEmail)
                confirmation.keepAsking(waits.retryRequests())
            }
            SetupSituation.Resumes -> firstSync.follow(checkNotNull(episode.signIn.ownerUid)) { show(episode, it) }
            is SetupSituation.LooksAtAccount -> untilSettled(episode) { lookAt(situation.uid, episode) }
            SetupSituation.DataOfOtherAccount -> untilSettled(episode) { askAboutOtherData(it, episode) }
        }
    }

    /**
     * [open] returns null when the data was taken over; it gets what stood in the way before. While a question is open,
     * nobody is asked anything. What throws is tried again with growing waits: the screen must not show a look which has
     * stopped.
     */
    private suspend fun untilSettled(episode: SetupEpisode, open: suspend (SetupObstacle?) -> SyncSetupState?) {
        suspend fun openAndShow(before: SetupObstacle?) = mutex.withLock {
            attempt("The first sign-in") { open(before) }.getOrElse { TRY_LATER }?.also { show(episode, it) }
        }
        var failuresInARow = 0
        var next = openAndShow(null)
        while (next != null) {
            next = when (val reached = next) {
                is SyncSetupState.NotNow ->
                    waits.await(episode, reached.reason, ++failuresInARow) ?: openAndShow(reached.reason)
                else -> episode.answered.receive()
            }
        }
    }

    private suspend fun lookAt(accountUid: String, episode: SetupEpisode): SyncSetupState? {
        show(episode, SyncSetupState.Looking)
        return when (val result = setup.run(TakeOverChoice.Automatic, accountUid)) {
            is TakeOverResult.Done -> null
            is TakeOverResult.Ask -> SyncSetupState.Asks(result.question)
            TakeOverResult.Refused -> TRY_LATER
            is TakeOverResult.Failed -> SyncSetupState.NotNow(result.obstacle)
        }
    }

    /**
     * The question needs no server. After an answer which could not reach it, it comes back only once the server does:
     * otherwise "try again" would offer an answer which cannot be carried out.
     */
    private suspend fun askAboutOtherData(before: SetupObstacle?, episode: SetupEpisode): SyncSetupState {
        if (before == SetupObstacle.Offline) {
            show(episode, SyncSetupState.Looking)
            val uid = episode.signIn.accountUid
            if (uid != null && !look.canReach(uid)) return SyncSetupState.NotNow(SetupObstacle.Offline)
        }
        val account = SetupSignIn.accountOf(accounts.session.value)
        val question = account?.let { otherData.question(it) }
        return question?.let { SyncSetupState.Asks(it) } ?: TRY_LATER
    }

    /** In [scope], so that a screen which goes away does not stop a take-over half way through its requests. */
    private suspend fun answer(accountUid: String, choice: TakeOverChoice): SyncSetupAnswer = scope.async {
        mutex.withLock {
            val episode = current.value?.takeIf { it.signIn.canAsk && it.signIn.accountUid == accountUid }
                ?: return@withLock SyncSetupAnswer.AskedAgain
            attempt("Answering the first sign-in") { carryOut(episode, choice, accountUid) }
                .getOrElse { report(episode, TRY_LATER, SyncSetupAnswer.NotNow) }
        }
    }.await()

    private suspend fun carryOut(episode: SetupEpisode, choice: TakeOverChoice, accountUid: String): SyncSetupAnswer {
        show(episode, SyncSetupState.Looking)
        if (choice.replaced != null) otherData.dropUnchangedRows()
        return when (val result = setup.run(choice, accountUid)) {
            is TakeOverResult.Done -> SyncSetupAnswer.Done
            is TakeOverResult.Ask -> report(episode, SyncSetupState.Asks(result.question), answerAfter(choice, result.question))
            TakeOverResult.Refused -> report(episode, TRY_LATER, SyncSetupAnswer.AskedAgain)
            is TakeOverResult.Failed -> report(episode, SyncSetupState.NotNow(result.obstacle), SyncSetupAnswer.NotNow)
        }
    }

    private fun report(episode: SetupEpisode, reached: SyncSetupState, answer: SyncSetupAnswer): SyncSetupAnswer {
        show(episode, reached)
        episode.answered.trySend(reached)
        return answer
    }

    /** Only while [episode] holds: an answer that comes late must not show over what another sign-in has made. */
    private fun show(episode: SetupEpisode, reached: SyncSetupState) {
        mutableState.update { if (current.value === episode) reached else it }
    }
}
