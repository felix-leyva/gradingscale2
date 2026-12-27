package de.felixlf.gradingscale2.entities.features.sharing

import arrow.core.Either
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.mine_snackbar_stop_failed
import de.felixlf.gradingscale2.core.ui.resources.mine_snackbar_stopped
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.uicomponents.uitext.ComposeUiText
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class MySharedUIModelImpl(
    override val scope: CoroutineScope,
    private val calls: SharingCalls,
    private val accountService: AccountService,
) : MySharedUIModel {
    private val state = MutableStateFlow<MySharedUIState>(MySharedUIState.Loading)
    private var watching: Job? = null
    private var loading: Job? = null
    private var running: PendingStop? = null
    private var waiting: Job? = null

    override val uiState: StateFlow<MySharedUIState> = combine(state, calls.stopped, ::without)
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), MySharedUIState.Loading)

    override fun sendCommand(command: MySharedCommand) {
        when (command) {
            MySharedCommand.Load -> watchAccount()
            MySharedCommand.Retry -> load()
            is MySharedCommand.AskStop -> ask(command.id)
            MySharedCommand.CancelStop -> cancel()
            MySharedCommand.ConfirmStop -> stop()
            MySharedCommand.Leave -> handOver()
        }
    }

    /** The list belongs to whoever is signed in: another account, or none, means another list. */
    private fun watchAccount() {
        if (watching != null) return
        watching = scope.launch {
            accountService.session.distinctUntilChangedBy(::identityOf).collect {
                // A stop which is still running belongs to the old list: it answers by snackbar.
                handOver()
                load()
            }
        }
    }

    private fun identityOf(session: AccountSession) = session::class to (session as? AccountSession.SignedIn)?.account?.uid

    private fun load() {
        loading?.cancel()
        state.value = MySharedUIState.Loading
        loading = scope.launch {
            state.value = calls.mine().fold(ifLeft = MySharedUIState::Failed, ifRight = { MySharedUIState.Loaded(it) })
        }
    }

    private fun ask(id: ShareId) = updateLoaded { loaded ->
        if (loaded.isStopping) {
            loaded
        } else {
            loaded.copy(confirming = loaded.items.firstOrNull { it.id == id }, stopError = null, stoppedName = null)
        }
    }

    private fun cancel() = updateLoaded { loaded ->
        if (loaded.isStopping) loaded else loaded.copy(confirming = null, stopError = null)
    }

    private fun stop() {
        val loaded = state.value as? MySharedUIState.Loaded ?: return
        val share = loaded.confirming ?: return
        if (loaded.isStopping) return
        state.value = loaded.copy(isStopping = true, stopError = null)
        val pending = PendingStop(share.name, calls.stop(share))
        running = pending
        waiting = scope.launch {
            val result = pending.call.await()
            running = null
            updateLoaded { stateAfter(result, share.name, it) }
        }
    }

    private fun stateAfter(
        result: Either<SharingError, Unit>,
        name: String,
        loaded: MySharedUIState.Loaded,
    ): MySharedUIState.Loaded = result.fold(
        ifLeft = { loaded.copy(isStopping = false, stopError = it) },
        ifRight = { loaded.copy(confirming = null, isStopping = false, stopError = null, stoppedName = name) },
    )

    private fun without(current: MySharedUIState, stopped: Set<StoppedShare>): MySharedUIState =
        if (current !is MySharedUIState.Loaded) {
            current
        } else {
            current.copy(
                items = current.items.filterNot { StoppedShare(it) in stopped }.toImmutableList(),
                confirming = current.confirming?.takeUnless { StoppedShare(it) in stopped },
            )
        }

    /** Nothing here waits for a running stop any more: its outcome is shown by snackbar. */
    private fun handOver() {
        waiting?.cancel()
        running?.let { pending ->
            calls.announceLater(pending.call) { result ->
                val message = result.fold(
                    ifLeft = { Res.string.mine_snackbar_stop_failed },
                    ifRight = { Res.string.mine_snackbar_stopped },
                )
                ComposeUiText(message, persistentListOf(pending.name))
            }
        }
        running = null
    }

    private fun updateLoaded(change: (MySharedUIState.Loaded) -> MySharedUIState.Loaded) = state.update { current ->
        if (current is MySharedUIState.Loaded) change(current) else current
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
