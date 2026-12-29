package de.felixlf.gradingscale2.entities.features.account.common

import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.coroutines.flow.MutableStateFlow

/** A setup state set by the test. */
internal class FakeSyncSetup(initial: SyncSetupState = SyncSetupState.Off) : SyncSetup {
    override val state = MutableStateFlow(initial)

    override fun start() = Unit

    override fun retry() = Unit

    override suspend fun combine(question: SyncSetupQuestion.BothHaveData): SyncSetupAnswer = error("not used")

    override suspend fun useAccountData(question: SyncSetupQuestion.BothHaveData): SyncSetupAnswer = error("not used")

    override suspend fun replaceOtherData(question: SyncSetupQuestion.DataOfOtherAccount): SyncSetupAnswer = error("not used")
}
