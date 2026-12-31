package de.felixlf.gradingscale2.entities.features.account.setup

import arrow.core.None
import arrow.core.Some
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.entities.sync.setup.SetupDirection
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The card on the screen of a new device. */
@OptIn(ExperimentalCoroutinesApi::class)
class FirstSyncNoticeUIModelTest {
    private val accounts = FakeAccountService()
    private val setup = FakeSyncSetup()
    private val sync = FakeSyncService()
    private val localData = OverviewDao()
    private var isConfigured = true
    private var hasOnlyExample = false

    private val server = object : SyncServer {
        override val isConfigured get() = this@FirstSyncNoticeUIModelTest.isConfigured

        override fun transport(uid: String, deviceId: String): SyncTransport = error("The card never talks to the server")
    }

    private fun TestScope.model(): FirstSyncNoticeUIModelImpl {
        val scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler))
        val sut = FirstSyncNoticeUIModelImpl(scope, accounts, setup, sync, server, localData) { hasOnlyExample }
        scope.launch { sut.uiState.collect {} }
        return sut
    }

    @Test
    fun `AC-7 a new device offers to sign in`() = runTest {
        assertEquals(FirstSyncNotice.SignInOffer, model().uiState.value)
    }

    @Test
    fun `AC-7 no offer once there is something here, or nobody knows`() = runTest {
        val overviews = listOf(
            Some(nothingHere.copy(rubrics = 1)),
            Some(nothingHere.copy(classes = 1)),
            Some(nothingHere.copy(students = 1)),
            Some(nothingHere.copy(evaluations = 1)),
            Some(nothingHere.copy(syncedUid = "uid-old")),
            None,
        )

        overviews.forEach { overview ->
            localData.overview = overview
            assertEquals(FirstSyncNotice.None, model().uiState.value, "$overview")
        }
    }

    @Test
    fun `the untouched example of a new install is nothing of the teacher`() = runTest {
        hasOnlyExample = true
        localData.overview = Some(nothingHere.copy(rubrics = 1))

        assertEquals(FirstSyncNotice.SignInOffer, model().uiState.value)
    }

    /** The use case reads what can be read, the overview counts the tables: a second rubric may be damaged. */
    @Test
    fun `no offer if there is anything beside the example`() = runTest {
        hasOnlyExample = true
        val example = nothingHere.copy(rubrics = 1)
        val overviews = listOf(
            example.copy(rubrics = 2),
            example.copy(classes = 1),
            example.copy(students = 1),
            example.copy(evaluations = 1),
            example.copy(syncedUid = "uid-old"),
        )

        overviews.forEach { overview ->
            localData.overview = Some(overview)
            assertEquals(FirstSyncNotice.None, model().uiState.value, "$overview")
        }
    }

    @Test
    fun `the offer goes when the example was edited meanwhile`() = runTest {
        hasOnlyExample = true
        localData.overview = Some(nothingHere.copy(rubrics = 1))
        val sut = model()
        hasOnlyExample = false

        sut.sendCommand(FirstSyncNoticeCommand.Shown)

        assertEquals(FirstSyncNotice.None, sut.uiState.value)
    }

    @Test
    fun `AC-7 no offer when signed in or without a sync server`() = runTest {
        isConfigured = false
        assertEquals(FirstSyncNotice.None, model().uiState.value)

        isConfigured = true
        accounts.session.value = AccountSession.SignedIn(testAccount(), survivesRestart = true)
        assertEquals(FirstSyncNotice.None, model().uiState.value)
    }

    @Test
    fun `AC-7 the offer is checked again when the card shows again`() = runTest {
        val sut = model()
        localData.overview = Some(nothingHere.copy(rubrics = 1))

        sut.sendCommand(FirstSyncNoticeCommand.Shown)

        assertEquals(FirstSyncNotice.None, sut.uiState.value)
    }

    @Test
    fun `AC-8 a download shows how far it is`() = runTest {
        val sut = model()

        setup.state.value = settingUp(SetupDirection.Download, done = 2, total = 10)

        assertEquals(FirstSyncNotice.Getting(done = 8, total = 40, isDownload = true), sut.uiState.value)
    }

    @Test
    fun `AC-8 after a restart the direction is unknown and there are no totals`() = runTest {
        val sut = model()

        setup.state.value = settingUp(SetupDirection.Combine, done = 2, total = null)

        assertEquals(FirstSyncNotice.Getting(done = null, total = null, isDownload = false), sut.uiState.value)
    }

    @Test
    fun `no card claims progress next to the card of a pause`() = runTest {
        val sut = model()
        accounts.session.value = AccountSession.SignedIn(testAccount(), survivesRestart = true)
        setup.state.value = settingUp(SetupDirection.Download, done = 2, total = 10)

        listOf(SyncPause.APP_TOO_OLD, SyncPause.SIGN_IN_EXPIRED, SyncPause.ACCOUNT_DELETED).forEach { reason ->
            sync.status.value = SyncStatus(SyncPhase.Paused(reason), waitingChanges = 0)
            assertEquals(FirstSyncNotice.None, sut.uiState.value, "$reason")

            sync.status.value = SyncStatus(SyncPhase.Syncing, waitingChanges = 0)
            assertEquals(FirstSyncNotice.Getting(done = 8, total = 40, isDownload = true), sut.uiState.value, "$reason")
        }
    }

    @Test
    fun `the card stays through a pause which has no card of its own`() = runTest {
        val sut = model()
        accounts.session.value = AccountSession.SignedIn(testAccount(), survivesRestart = true)
        setup.state.value = settingUp(SetupDirection.Download, done = 2, total = 10)

        listOf(SyncPause.WRITING_PAUSED, SyncPause.EMAIL_NOT_CONFIRMED, SyncPause.OTHER_ACCOUNT).forEach { reason ->
            sync.status.value = SyncStatus(SyncPhase.Paused(reason), waitingChanges = 0)
            assertEquals(FirstSyncNotice.Getting(done = 8, total = 40, isDownload = true), sut.uiState.value, "$reason")
        }
    }

    @Test
    fun `AC-8 no card while this device sends or combines`() = runTest {
        val sut = model()

        listOf(SetupDirection.Upload, SetupDirection.Combine).forEach { direction ->
            setup.state.value = settingUp(direction)
            assertEquals(FirstSyncNotice.None, sut.uiState.value, "$direction")
        }
        setup.state.value = SyncSetupState.Done
        assertEquals(FirstSyncNotice.SignInOffer, sut.uiState.value)
    }
}
