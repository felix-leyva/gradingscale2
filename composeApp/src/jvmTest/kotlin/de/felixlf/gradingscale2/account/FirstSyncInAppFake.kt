package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.sync.setup.DataCounts
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupAnswer
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import de.felixlf.gradingscale2.entities.usecases.rubric.HasOnlyUntouchedExampleUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.dsl.module

/** A first sync which notes the answers; "replace" leads on to the terms, as in the engine. There is no sync server, so no card either. */
internal class FirstSyncInAppFake {
    val state = MutableStateFlow<SyncSetupState>(SyncSetupState.Off)

    private val counts = DataCounts(rubrics = 1, classes = 1, students = 1, evaluations = 1, ownScales = 0)
    val question = SyncSetupQuestion.BothHaveData("uid", here = counts, inAccount = counts, lastDevice = null, lastChange = null)

    val terms = SyncSetupQuestion.AcceptTerms("uid")
    val otherData = SyncSetupQuestion.DataOfOtherAccount(
        ownerUid = "owner",
        accountUid = "uid",
        ownerEmail = "eva@example.com",
        signedInEmail = "ana@example.com",
        unsentChanges = 0,
    )
    val accepted = mutableListOf<SyncSetupQuestion.AcceptTerms>()

    var combined = 0
        private set

    private val setup = object : SyncSetup {
        override val state = this@FirstSyncInAppFake.state
        override fun start() = Unit
        override fun retry() = Unit
        override suspend fun combine(question: SyncSetupQuestion.BothHaveData) = SyncSetupAnswer.Done.also { combined++ }
        override suspend fun useAccountData(question: SyncSetupQuestion.BothHaveData): SyncSetupAnswer = error("not used")
        override suspend fun replaceOtherData(question: SyncSetupQuestion.DataOfOtherAccount): SyncSetupAnswer {
            state.value = SyncSetupState.Asks(terms.copy(after = question))
            return SyncSetupAnswer.AnotherQuestion
        }

        override suspend fun acceptTerms(question: SyncSetupQuestion.AcceptTerms): SyncSetupAnswer {
            accepted += question
            state.value = SyncSetupState.Done
            return SyncSetupAnswer.Done
        }
    }

    private val server = object : SyncServer {
        override val isConfigured = false
        override fun transport(uid: String, deviceId: String): SyncTransport = error("not used")
    }

    val module = module {
        single<SyncSetup> { setup }
        single<SyncServer> { server }
        single { HasOnlyUntouchedExampleUseCase { error("not used") } }
    }
}
