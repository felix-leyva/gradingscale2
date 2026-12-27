package de.felixlf.gradingscale2.entities.features.sharing

import arrow.core.Either
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.report_failed
import de.felixlf.gradingscale2.entities.sharing.ReportReceipt
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.uicomponents.uitext.ComposeUiText
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class ReportUIModelImpl(
    override val scope: CoroutineScope,
    private val calls: SharingCalls,
) : ReportUIModel {
    private val state = MutableStateFlow(ReportUIState())
    private var running: Deferred<Either<SharingError, ReportReceipt>>? = null

    override val uiState: StateFlow<ReportUIState> = state.asStateFlow()

    override fun sendCommand(command: ReportCommand) {
        when (command) {
            is ReportCommand.Select -> state.update { if (it.isSending) it else it.copy(reason = command.reason, error = null) }
            is ReportCommand.Send -> send(command.id)
            ReportCommand.Leave -> leave()
        }
    }

    private fun send(id: ShareId) {
        val form = state.value
        val reason = form.reason ?: return
        if (!form.canSend) return
        state.value = form.copy(isSending = true, error = null)
        val call = calls.report(id, reason)
        running = call
        scope.launch {
            val result = call.await()
            running = null
            state.update { current ->
                result.fold(
                    ifLeft = { current.copy(isSending = false, error = it) },
                    ifRight = { current.copy(isSending = false, isSent = true) },
                )
            }
        }
    }

    private fun leave() {
        running?.let { call ->
            calls.announceLater(call) { result ->
                result.leftOrNull()?.let { ComposeUiText(Res.string.report_failed, persistentListOf()) }
            }
        }
        running = null
    }
}
