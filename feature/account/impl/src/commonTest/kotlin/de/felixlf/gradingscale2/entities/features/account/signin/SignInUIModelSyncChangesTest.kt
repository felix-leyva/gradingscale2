package de.felixlf.gradingscale2.entities.features.account.signin

import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncNotices
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The row of the signed-in step which leads to "What sync changed" (#122). */
class SignInUIModelSyncChangesTest {
    private val refused = SyncNotice.NotAccepted(
        subject = RowKey(SyncCollectionType.Rubrics, persistentListOf("r")),
        name = "Oral exam",
        evaluationName = null,
        isDeletion = false,
        code = "X",
    )

    private fun signedIn() = FakeAccountService(AccountSession.SignedIn(testAccount(), survivesRestart = true))

    private fun TestScope.createSUT(notices: FakeSyncNotices) = signInModel(signedIn(), notices = notices)

    private fun SignInUIModel.nextEvent() = events.tryReceive().getOrNull()

    @Test
    fun theRowShowsOnlyWhileTheListHasEntries() = runTest {
        val notices = FakeSyncNotices()
        val sut = createSUT(notices)
        assertFalse(sut.uiState.value.hasSyncChanges)

        notices.notices.value = persistentListOf(refused)
        assertTrue(sut.uiState.value.hasSyncChanges)

        notices.notices.value = persistentListOf()
        assertFalse(sut.uiState.value.hasSyncChanges)
    }

    @Test
    fun aTapAsksForTheListOnce() = runTest {
        val sut = createSUT(FakeSyncNotices(refused))

        sut.sendCommand(SignInCommand.ShowSyncChanges)
        sut.sendCommand(SignInCommand.ShowSyncChanges)

        assertEquals(SignInUIEvent.ShowSyncChanges, sut.nextEvent())
        assertNull(sut.nextEvent())
    }

    @Test
    fun withAnEmptyListThereIsNothingToAskFor() = runTest {
        val sut = createSUT(FakeSyncNotices())

        sut.sendCommand(SignInCommand.ShowSyncChanges)

        assertNull(sut.nextEvent())
    }

    @Test
    fun aSignedOutTeacherCannotAskForIt() = runTest {
        val sut = signInModel(FakeAccountService(), notices = FakeSyncNotices(refused))

        sut.sendCommand(SignInCommand.ShowSyncChanges)

        assertNull(sut.nextEvent())
    }
}
