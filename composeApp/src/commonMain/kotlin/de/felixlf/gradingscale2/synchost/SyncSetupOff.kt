package de.felixlf.gradingscale2.synchost

import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The [SyncSetup] of a build without sync: nothing is looked at and nothing is written. It never asks, so no screen has a
 * question to answer it with.
 */
internal data object SyncSetupOff : SyncSetup {
    override val state: StateFlow<SyncSetupState> = MutableStateFlow<SyncSetupState>(SyncSetupState.Off).asStateFlow()

    override fun start() = Unit

    override fun retry() = Unit

    override suspend fun combine(question: SyncSetupQuestion.BothHaveData) = SyncSetupAnswer.NotNow

    override suspend fun useAccountData(question: SyncSetupQuestion.BothHaveData) = SyncSetupAnswer.NotNow

    override suspend fun replaceOtherData(question: SyncSetupQuestion.DataOfOtherAccount) = SyncSetupAnswer.NotNow

    override suspend fun acceptTerms(question: SyncSetupQuestion.AcceptTerms) = SyncSetupAnswer.NotNow
}
