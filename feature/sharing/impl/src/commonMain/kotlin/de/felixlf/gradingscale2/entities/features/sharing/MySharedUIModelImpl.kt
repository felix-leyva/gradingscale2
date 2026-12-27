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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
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

    override val uiState: StateFlow<MySharedUIState> = state.asStateFlow()

    override fun sendCommand(command: MySharedCommand) {
        when (command) {
            MySharedCommand.Load -> watchAccount()
            MySharedCommand.Retry -> load()
            is MySharedCommand.AskStop -> ask(command.id)
            MySharedCommand.CancelStop -> cancel()
            MySharedCommand.ConfirmStop -> stop()
            MySharedCommand.Leave -> leave()
        }
    }

    /** The list belongs to whoever is signed in: another account, or none, means another list. */
    private fun watchAccount() {
        if (watching != null) return
        watching = scope.launch {
            accountService.session.distinctUntilChangedBy(::identityOf).collect { load() }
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
        if (loaded.isStopping) loaded else loaded.copy(confirming = loaded.items.firstOrNull { it.id == id }, stopError = null)
    }

    private fun cancel() = updateLoaded { loaded ->
        if (loaded.isStopping) loaded else loaded.copy(confirming = null, stopError = null)
    }

    private fun stop() {
        val loaded = state.value as? MySharedUIState.Loaded ?: return
        val share = loaded.confirming ?: return
        if (loaded.isStopping) return
        state.value = loaded.copy(isStopping = true, stopError = null)
        val pending = PendingStop(share.name, calls.stop(share.id))
        running = pending
        scope.launch {
            val result = pending.call.await()
            running = null
            updateLoaded { stateAfter(result, share.id, it) }
        }
    }

    private fun stateAfter(
        result: Either<SharingError, Unit>,
        id: ShareId,
        loaded: MySharedUIState.Loaded,
    ): MySharedUIState.Loaded = result.fold(
        ifLeft = { loaded.copy(isStopping = false, stopError = it) },
        ifRight = {
            MySharedUIState.Loaded(loaded.items.filterNot { it.id == id }.toImmutableList())
        },
    )

    private fun leave() {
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
}
