package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.mine_snackbar_stop_failed
import de.felixlf.gradingscale2.core.ui.resources.mine_snackbar_stopped
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.uicomponents.uitext.ComposeUiText
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.plus
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class MySharedUIModelTest {
    private val catalog = FakeSharedCatalog().apply { shares += listOf(OwnShares.first, OwnShares.second) }
    private val accounts = FakeSessionAccountService()
    private val snackbars = mutableListOf<Any>()

    private fun TestScope.app() = SharingCalls(
        catalog = catalog,
        showSnackbar = ShowTextSnackbarUseCase { message, _ -> snackbars += message },
        scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
    )

    private fun TestScope.window(calls: SharingCalls = app()): MySharedUIModelImpl = MySharedUIModelImpl(
        scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        calls = calls,
        accountService = accounts,
    ).also {
        it.uiState.launchIn(backgroundScope + UnconfinedTestDispatcher(testScheduler))
        it.sendCommand(MySharedCommand.Load)
    }

    private val MySharedUIModelImpl.loaded get() = uiState.value as MySharedUIState.Loaded

    private fun MySharedUIModelImpl.stop(index: Int) {
        sendCommand(MySharedCommand.AskStop(loaded.items[index].id))
        sendCommand(MySharedCommand.ConfirmStop)
    }

    @Test
    fun theListIsReadOnce_alsoWhenTheWindowAsksAgain() = runTest {
        val sut = window()
        sut.sendCommand(MySharedCommand.Load)

        assertEquals(MySharedUIState.Loaded(persistentListOf(OwnShares.first, OwnShares.second)), sut.uiState.value)
        assertEquals(1, catalog.listings)
    }

    @Test
    fun aListWhichCannotBeReadCanBeTriedAgain() = runTest {
        catalog.failure = SharingError.Unreachable
        val sut = window()
        assertEquals(MySharedUIState.Failed(SharingError.Unreachable), sut.uiState.value)

        catalog.failure = null
        sut.sendCommand(MySharedCommand.Retry)

        assertEquals(2, sut.loaded.items.size)
    }

    @Test
    fun anotherAccount_meansAnotherList_andNoQuestionAboutTheOldOne() = runTest {
        val sut = window()
        sut.sendCommand(MySharedCommand.AskStop(OwnShares.first.id))
        catalog.shares.removeAt(0)

        accounts.session.value = signedIn("teacher")

        assertEquals(MySharedUIState.Loaded(persistentListOf(OwnShares.second)), sut.uiState.value)
        sut.sendCommand(MySharedCommand.ConfirmStop)
        assertEquals(emptyList(), catalog.removed)
    }

    @Test
    fun stoppingAsksFirst_thenTheLineLeaves() = runTest {
        val sut = window()
        sut.sendCommand(MySharedCommand.AskStop(OwnShares.second.id))
        assertEquals(OwnShares.second, sut.loaded.confirming)
        sut.sendCommand(MySharedCommand.CancelStop)
        sut.sendCommand(MySharedCommand.ConfirmStop)
        assertEquals(emptyList(), catalog.removed)

        sut.stop(1)

        assertEquals(listOf(OwnShares.second.id), catalog.removed)
        assertEquals(
            MySharedUIState.Loaded(persistentListOf(OwnShares.first), stoppedName = OwnShares.second.name),
            sut.uiState.value,
        )
        assertEquals(emptyList(), snackbars)
    }

    @Test
    fun aRefusedStop_keepsTheLine_andSaysSoInTheQuestion() = runTest {
        val sut = window()
        catalog.failure = SharingError.Rejected

        sut.stop(0)

        assertEquals(OwnShares.first, sut.loaded.confirming)
        assertEquals(SharingError.Rejected, sut.loaded.stopError)
        assertEquals(false, sut.loaded.isStopping)
        assertEquals(2, sut.loaded.items.size)
    }

    @Test
    fun whileStopping_nothingElseCanBeChosen_andASecondTapDoesNothing() = runTest {
        val sut = window()
        catalog.gate = CompletableDeferred()
        sut.stop(0)

        sut.sendCommand(MySharedCommand.ConfirmStop)
        sut.sendCommand(MySharedCommand.CancelStop)
        sut.sendCommand(MySharedCommand.AskStop(OwnShares.second.id))

        assertEquals(listOf(OwnShares.first.id), catalog.removed)
        assertEquals(OwnShares.first, sut.loaded.confirming)
        assertEquals(true, sut.loaded.isStopping)
    }

    @Test
    fun aStopWhoseWindowIsClosed_isSaidBySnackbar() = runTest {
        val gate = CompletableDeferred<Unit>()
        catalog.gate = gate
        val sut = window()
        sut.stop(0)
        sut.sendCommand(MySharedCommand.Leave)

        gate.complete(Unit)

        assertEquals<List<Any>>(
            listOf(ComposeUiText(Res.string.mine_snackbar_stopped, persistentListOf(OwnShares.first.name))),
            snackbars,
        )
    }

    @Test
    fun aFailedStopWhoseWindowIsClosed_isSaidToo() = runTest {
        val gate = CompletableDeferred<Unit>()
        catalog.gate = gate
        val sut = window()
        catalog.failure = SharingError.Unreachable
        sut.stop(0)
        sut.sendCommand(MySharedCommand.Leave)

        gate.complete(Unit)

        assertEquals<List<Any>>(
            listOf(ComposeUiText(Res.string.mine_snackbar_stop_failed, persistentListOf(OwnShares.first.name))),
            snackbars,
        )
    }

    @Test
    fun aWindowOpenedDuringAStop_joinsIt() = runTest {
        val gate = CompletableDeferred<Unit>()
        catalog.gate = gate
        val calls = app()
        window(calls).apply {
            stop(0)
            sendCommand(MySharedCommand.Leave)
        }

        val reopened = window(calls)
        reopened.stop(0)
        gate.complete(Unit)

        assertEquals(listOf(OwnShares.first.id), catalog.removed)
        assertEquals(persistentListOf(OwnShares.second), reopened.loaded.items)
    }

    @Test
    fun aListReadBeforeAStopEnded_doesNotBringTheLineBack() = runTest {
        val calls = app()
        val first = window(calls)
        val listGate = CompletableDeferred<Unit>()
        catalog.listGate = listGate
        val reopened = window(calls)

        first.stop(0)
        listGate.complete(Unit)

        assertEquals(persistentListOf(OwnShares.second), reopened.loaded.items)
    }

    @Test
    fun aStopWhichFailsAfterTheAccountChanged_isSaidBySnackbar_notUnderAnotherQuestion() = runTest {
        val gate = CompletableDeferred<Unit>()
        catalog.gate = gate
        val sut = window()
        catalog.failure = SharingError.Unreachable
        sut.stop(0)
        catalog.failure = null
        accounts.session.value = signedIn("teacher")
        sut.sendCommand(MySharedCommand.AskStop(OwnShares.second.id))

        gate.complete(Unit)

        assertEquals(OwnShares.second, sut.loaded.confirming)
        assertEquals(null, sut.loaded.stopError)
        assertEquals<List<Any>>(
            listOf(ComposeUiText(Res.string.mine_snackbar_stop_failed, persistentListOf(OwnShares.first.name))),
            snackbars,
        )
    }

    @Test
    fun aStopWhichEndsAfterTheAccountChanged_leavesTheNewQuestionOpen() = runTest {
        val gate = CompletableDeferred<Unit>()
        catalog.gate = gate
        val sut = window()
        sut.stop(0)
        accounts.session.value = signedIn("teacher")
        sut.sendCommand(MySharedCommand.AskStop(OwnShares.second.id))

        gate.complete(Unit)

        assertEquals(OwnShares.second, sut.loaded.confirming)
        assertEquals(persistentListOf(OwnShares.second), sut.loaded.items)
        assertEquals(1, snackbars.size)
    }

    @Test
    fun aWindowOpenedDuringAStop_losesTheLineWhenItEnds() = runTest {
        val gate = CompletableDeferred<Unit>()
        catalog.gate = gate
        val calls = app()
        window(calls).apply {
            stop(0)
            sendCommand(MySharedCommand.Leave)
        }
        val reopened = window(calls)
        reopened.sendCommand(MySharedCommand.AskStop(OwnShares.first.id))

        gate.complete(Unit)

        assertEquals(MySharedUIState.Loaded(persistentListOf(OwnShares.second)), reopened.uiState.value)
    }

    @Test
    fun theSameIdOnlineAgain_isListed_soThatItCanBeStopped() = runTest {
        val calls = app()
        window(calls).stop(0)
        val again = OwnShares.first.copy(createdAt = 3)
        catalog.shares.add(0, again)

        assertEquals(persistentListOf(again, OwnShares.second), window(calls).loaded.items)
    }

    private fun signedIn(uid: String) =
        AccountSession.SignedIn(Account(uid, "t@example.com", AccountProvider.Password, true), survivesRestart = true)
}
