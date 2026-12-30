package de.felixlf.gradingscale2.entities.features.account.setup

import arrow.core.Either
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.sync.setup.DataCounts
import de.felixlf.gradingscale2.entities.sync.setup.FirstSyncPart
import de.felixlf.gradingscale2.entities.sync.setup.FirstSyncProgress
import de.felixlf.gradingscale2.entities.sync.setup.SetupDirection
import de.felixlf.gradingscale2.entities.sync.setup.SyncGroup
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.usecases.account.SignOutUseCase
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlin.time.Clock
import kotlin.time.Instant

internal const val NOW = 1_000_000_000L

internal val bothHaveData = SyncSetupQuestion.BothHaveData(
    accountUid = "uid-1",
    here = DataCounts(rubrics = 2, classes = 1, students = 20, evaluations = 30, ownScales = 0),
    inAccount = DataCounts(rubrics = 5, classes = 3, students = 70, evaluations = 90, ownScales = 1),
    lastDevice = null,
    lastChange = NOW - 60_000,
)

internal val otherAccount = SyncSetupQuestion.DataOfOtherAccount(
    ownerUid = "uid-old",
    accountUid = "uid-1",
    ownerEmail = "old@school.example",
    signedInEmail = "new@school.example",
    unsentChanges = 4,
)

internal val asksBoth = SyncSetupState.Asks(bothHaveData)

internal fun settingUp(direction: SetupDirection, done: Int = 1, total: Int? = 10) = SyncSetupState.SettingUp(
    FirstSyncProgress(direction, SyncGroup.entries.map { FirstSyncPart(it, done, total) }.toImmutableList()),
)

/** The model of the window, a fake engine under it and the events it sent. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class FirstSyncTestRun(test: TestScope) {
    val setup = FakeSyncSetup()
    val sync = FakeSyncService()
    var signOutResult: Either<AccountError, Unit> = Unit.right()
    var signOuts = 0
    var signOutGate: CompletableDeferred<Unit>? = null

    private val signOut = SignOutUseCase {
        signOuts++
        signOutGate?.await()
        signOutResult.onRight { setup.state.value = SyncSetupState.Off }
    }

    private val clock = object : Clock {
        override fun now() = Instant.fromEpochMilliseconds(NOW)
    }

    val sut = FirstSyncUIModelImpl(
        scope = CoroutineScope(test.backgroundScope.coroutineContext + UnconfinedTestDispatcher(test.testScheduler)),
        setup = setup,
        sync = sync,
        signOut = signOut,
        clock = clock,
    )

    val step get() = sut.uiState.value.step

    fun reach(vararg states: SyncSetupState) = states.forEach { setup.state.value = it }

    fun send(vararg commands: FirstSyncCommand) = commands.forEach(sut::sendCommand)

    fun events() = generateSequence { sut.events.tryReceive().getOrNull() }.toList()

    /** Continue, and the screens are closed. */
    fun answer() = send(FirstSyncCommand.Continue, FirstSyncCommand.ScreensLeft)
}
