package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.sharing.SharingRules
import de.felixlf.gradingscale2.entities.usecases.sharing.AcceptSharingRulesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetAcceptedSharingRulesUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal class SharingRulesUIModelImpl(
    override val scope: CoroutineScope,
    getAcceptedRules: GetAcceptedSharingRulesUseCase,
    private val acceptRules: AcceptSharingRulesUseCase,
) : SharingRulesUIModel {
    private val progress = MutableStateFlow(SharingRulesUIState())

    override val events: Channel<SharingRulesEvent> = Channel(Channel.BUFFERED)

    override val uiState: StateFlow<SharingRulesUIState> = combine(getAcceptedRules(), progress) { accepted, current ->
        current.copy(hasChanged = SharingRules.hasChangedSince(accepted))
    }.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SharingRulesUIState())

    override fun sendCommand(command: SharingRulesCommand) {
        when (command) {
            SharingRulesCommand.Accept -> accept()
        }
    }

    /** A store which fails says so and leaves the step, to try again. */
    private fun accept() {
        if (progress.value.isAccepting) return
        progress.value = SharingRulesUIState(isAccepting = true)
        scope.launch {
            acceptRules().fold(
                ifEmpty = { progress.value = SharingRulesUIState(hasFailed = true) },
                ifSome = { events.send(SharingRulesEvent.Accepted) },
            )
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
