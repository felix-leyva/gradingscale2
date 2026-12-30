package de.felixlf.gradingscale2.entities.features.account.panel

import arrow.core.Either
import arrow.core.Option
import arrow.core.Some
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountDeletionDao
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.FakeLocalDataDao
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncNotices
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.features.account.setup.FakeSyncSetup
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.network.LoginState
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.usecases.account.DeletionOverview
import de.felixlf.gradingscale2.entities.usecases.account.LocalDataOwner
import de.felixlf.gradingscale2.entities.usecases.account.SignOutData
import de.felixlf.gradingscale2.entities.usecases.account.SignOutProblem
import de.felixlf.gradingscale2.entities.usecases.account.SignOutResult
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher

internal val panelNow = Instant.fromEpochMilliseconds(1_000_000_000_000)

internal val signedInTeacher = AccountSession.SignedIn(testAccount(), survivesRestart = true)

/** The panel's model around fakes. Set them up first, then [open]. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class PanelTestRun(private val test: TestScope, session: AccountSession = signedInTeacher) {
    val service = FakeAccountService(session)
    val deletion = DeletionFakes(service).apply { offersSharing = true }
    val record = FakeAccountDeletionDao()
    val sync = FakeSyncService()
    val setup = FakeSyncSetup().apply { state.value = SyncSetupState.Done }
    val notices = FakeSyncNotices()
    val devices = FakeAccountDevices()
    val localData = FakeLocalDataDao()

    var now = panelNow
    var canDeleteAccount = true

    /** Whose data is here; None = cannot be read. */
    var overview: Option<DeletionOverview> = Some(DeletionFakes.overviewOf(LocalDataOwner.ThisAccount))
    val overviewsAskedFor = mutableListOf<String>()

    /** What the sign-out was asked to do with the data. */
    val signOuts = mutableListOf<SignOutData>()
    var signOutResult: Either<SignOutProblem, SignOutResult> = SignOutResult.Done.right()
    var signOutGate: CompletableDeferred<Unit>? = null

    /** What the server says when the marker of a deletion was found. */
    var loginState = LoginState.Unclear
    var loginGate: CompletableDeferred<Unit>? = null

    private val clock = object : Clock {
        override fun now() = this@PanelTestRun.now
    }

    /** The model with somebody watching it, as the window does. */
    fun open(): AccountPanelUIModelImpl {
        val scope = CoroutineScope(test.backgroundScope.coroutineContext + UnconfinedTestDispatcher(test.testScheduler))
        val model = AccountPanelUIModelImpl(
            scope = scope,
            accountService = service,
            deletionServer = deletion.server(canDeleteAccount),
            deletionDao = record,
            localData = localData,
            sync = sync,
            setup = setup,
            notices = notices,
            devices = devices,
            lookups = PanelLookups(service, deletion.accountShares, deletion.check),
            signOutOffer = SignOutOffer(
                getOverview = { uid ->
                    overviewsAskedFor += uid
                    overview
                },
                deletionDao = record,
                localData = localData,
            ),
            signOutOfDevice = { data ->
                signOuts += data
                signOutGate?.await()
                signOutResult.onRight { service.session.value = AccountSession.SignedOut }
            },
            askWhetherAccountIsGone = {
                loginGate?.await()
                loginState
            },
            clock = clock,
        )
        scope.launch { model.uiState.collect {} }
        return model
    }
}

internal fun AccountPanelUIModel.sentEvents(): List<AccountPanelUIEvent> = generateSequence { events.tryReceive().getOrNull() }.toList()
