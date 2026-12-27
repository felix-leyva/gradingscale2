package de.felixlf.gradingscale2.entities.features.sharing

import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sharing.NewShare
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.sharing.ShareMeta
import de.felixlf.gradingscale2.entities.sharing.SharedContent
import de.felixlf.gradingscale2.feature.sharing.api.ShareTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class ShareUIModelImpl(
    override val scope: CoroutineScope,
    private val source: ShareSource,
    private val publisher: SharePublisher,
    accountService: AccountService,
    /** The device's country, to pre-fill the form. */
    private val defaultCountry: String?,
) : ShareUIModel {
    private val state = MutableStateFlow<ShareUIState>(ShareUIState.Loading)
    private var target: ShareTarget? = null
    private var running: SharePublication? = null

    override val uiState: StateFlow<ShareUIState> = combine(state, accountService.session) { current, session ->
        if (current is ShareUIState.Form) current.copy(notice = noticeOf(session)) else current
    }.stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ShareUIState.Loading)

    override fun sendCommand(command: ShareCommand) {
        when (command) {
            is ShareCommand.Load -> load(command.target)
            is ShareCommand.Edit -> edit(command.change)
            ShareCommand.Submit -> submit()
            ShareCommand.Leave -> leave()
        }
    }

    private fun load(requested: ShareTarget) {
        if (target == requested) return
        target = requested
        state.value = ShareUIState.Loading
        scope.launch {
            state.value = source.read(requested).fold(ifLeft = ShareUIState::Blocked, ifRight = ::formOf)
        }
    }

    private fun formOf(item: ShareItem): ShareUIState {
        val details = ShareDetails(
            name = item.name,
            country = defaultCountry,
            subject = (item as? ShareItem.Rubric)?.rubric?.subject.orEmpty(),
        )
        return ShareContentRule.of(item, details).fold(
            ifLeft = ShareUIState::Blocked,
            ifRight = { ShareUIState.Form(itemName = item.name, isRubric = item is ShareItem.Rubric, details = details) },
        )
    }

    private fun edit(change: (ShareDetails) -> ShareDetails) = state.update { current ->
        if (current is ShareUIState.Form && !current.isSending) {
            current.copy(details = change(current.details), error = null)
        } else {
            current
        }
    }

    private fun submit() {
        val form = state.value as? ShareUIState.Form ?: return
        val shared = target ?: return
        val country = form.details.country ?: return
        if (!form.canSubmit) return
        state.value = form.copy(isSending = true, error = null)
        scope.launch {
            source.read(shared)
                .fold(
                    ifLeft = { state.value = ShareUIState.Blocked(it) },
                    ifRight = { item -> send(shared, item, form, country) },
                )
        }
    }

    private suspend fun send(shared: ShareTarget, item: ShareItem, form: ShareUIState.Form, country: String) {
        ShareContentRule.of(item, form.details).fold(
            ifLeft = { state.value = ShareUIState.Blocked(it) },
            ifRight = { content ->
                val candidate = NewShare(ShareId.random(), metaOf(form, country), content)
                val publication = publisher.publish(shared, candidate)
                running = publication
                val result = publication.result.await()
                running = null
                state.value = result.fold(
                    ifLeft = { form.copy(error = it, isSending = false) },
                    ifRight = { published ->
                        ShareUIState.Done(
                            name = publication.share.meta.name,
                            country = country,
                            isRubric = content is SharedContent.RubricWithScale,
                            waitsForReview = published.waitsForReview,
                        )
                    },
                )
            },
        )
    }

    private fun metaOf(form: ShareUIState.Form, country: String) = ShareMeta(
        country = country,
        name = form.details.name.trim(),
        city = form.details.city.trimmedOrNull(),
        subject = if (form.isRubric) form.details.subject.trimmedOrNull() else null,
        sharedBy = form.details.sharedBy.trimmedOrNull(),
    )

    private fun String.trimmedOrNull(): String? = trim().takeIf { it.isNotEmpty() }

    private fun leave() {
        running?.let(publisher::reportBySnackbar)
        running = null
    }

    private fun noticeOf(session: AccountSession): ShareNotice = when (session) {
        AccountSession.SignedOut -> ShareNotice.SignedOut
        is AccountSession.SignedIn -> if (session.account.isEmailConfirmed) ShareNotice.None else ShareNotice.Unconfirmed
        is AccountSession.SignInExpired -> ShareNotice.SignInExpired
        AccountSession.Restoring -> ShareNotice.None
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
