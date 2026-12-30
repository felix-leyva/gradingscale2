package de.felixlf.gradingscale2.entities.features.sharing

import arrow.core.Either
import arrow.core.raise.either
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
    private val rules: ShareRulesGate,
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
            ShareCommand.AcceptRules -> acceptRules()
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
            val read = source.read(requested).fold(ifLeft = ShareUIState::Blocked, ifRight = ::formOf)
            state.value = if (read is ShareUIState.Form) rules.before(read) else read
        }
    }

    private fun acceptRules() {
        val shown = state.value as? ShareUIState.Rules ?: return
        if (shown.isAccepting) return
        val step = shown.copy(isAccepting = true, hasFailed = false)
        state.value = step
        scope.launch {
            val passed = rules.accept(step)
            state.update { if (it == step) passed else it }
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
            ifRight = { content -> firstForm(item.name, details, content) },
        )
    }

    private fun firstForm(itemName: String, details: ShareDetails, content: SharedContent): ShareUIState.Form {
        val rubric = content as? SharedContent.RubricWithScale
        return ShareUIState.Form(
            itemName = itemName,
            isRubric = rubric != null,
            details = details,
            scaleName = rubric?.scale?.gradeScaleName,
            hasDescriptors = rubric != null && rubric.rubric.descriptors.isNotEmpty(),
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
        val publication = publisher.publish(shared, form.details.name.trim()) { candidate(shared, form, country) }
        running = publication
        scope.launch {
            val outcome = publication.outcome.await()
            running = null
            state.value = stateAfter(outcome, form)
        }
    }

    /** The item is read again, so that what is stored now is what is sent. */
    private suspend fun candidate(
        shared: ShareTarget,
        form: ShareUIState.Form,
        country: String,
    ): Either<ShareBlocker, NewShare> = either {
        val content = ShareContentRule.of(source.read(shared).bind(), form.details).bind()
        NewShare(ShareId.random(), metaOf(form, country), content)
    }

    private fun stateAfter(outcome: ShareOutcome, form: ShareUIState.Form): ShareUIState = when (outcome) {
        is ShareOutcome.Blocked -> ShareUIState.Blocked(outcome.blocker)
        is ShareOutcome.Sent -> outcome.result.fold(
            ifLeft = { form.copy(error = it, isSending = false) },
            ifRight = { published ->
                ShareUIState.Done(
                    name = outcome.share.meta.name,
                    country = outcome.share.meta.country,
                    isRubric = form.isRubric,
                    waitsForReview = published.waitsForReview,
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
        is AccountSession.SignInExpired -> ShareNotice.SignInExpired
        // An account needs no notice, confirmed or not: what it shares appears at once.
        is AccountSession.SignedIn, AccountSession.Restoring -> ShareNotice.None
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
