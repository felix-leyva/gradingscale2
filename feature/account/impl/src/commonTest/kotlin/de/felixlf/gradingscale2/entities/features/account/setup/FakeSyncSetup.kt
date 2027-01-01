package de.felixlf.gradingscale2.entities.features.account.setup

import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

/** [calls] records what was asked, [answered] with which question; a [gate] holds an answer until it completes. */
internal class FakeSyncSetup : SyncSetup {
    override val state = MutableStateFlow<SyncSetupState>(SyncSetupState.Off)
    val calls = mutableListOf<String>()
    val answered = mutableListOf<SyncSetupQuestion>()
    var answer = SyncSetupAnswer.Done
    var gate: CompletableDeferred<Unit>? = null

    override fun start() = Unit

    override fun retry() {
        calls += "retry"
    }

    override suspend fun combine(question: SyncSetupQuestion.BothHaveData) = take("combine", question)

    override suspend fun useAccountData(question: SyncSetupQuestion.BothHaveData) = take("useAccountData", question)

    override suspend fun replaceOtherData(question: SyncSetupQuestion.DataOfOtherAccount) = take("replaceOtherData", question)

    override suspend fun acceptTerms(question: SyncSetupQuestion.AcceptTerms) = take("acceptTerms", question)

    private suspend fun take(call: String, question: SyncSetupQuestion): SyncSetupAnswer {
        calls += call
        answered += question
        gate?.await()
        return answer
    }
}
