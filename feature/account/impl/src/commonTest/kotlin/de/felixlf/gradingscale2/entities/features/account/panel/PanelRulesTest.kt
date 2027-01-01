package de.felixlf.gradingscale2.entities.features.account.panel

import de.felixlf.gradingscale2.entities.sync.SyncPause
import de.felixlf.gradingscale2.entities.sync.SyncPhase
import de.felixlf.gradingscale2.entities.sync.SyncStatus
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.device.AccountDeviceList
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import de.felixlf.gradingscale2.entities.sync.notice.SyncChange
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.notice.toSyncChanges
import de.felixlf.gradingscale2.entities.sync.setup.FirstSyncProgress
import de.felixlf.gradingscale2.entities.sync.setup.SetupDirection
import de.felixlf.gradingscale2.entities.sync.setup.SetupObstacle
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupQuestion
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.entities.sync.store.DeletedWhere
import de.felixlf.gradingscale2.features.account.panel.previewPanel
import de.felixlf.gradingscale2.features.account.panel.previewPanelExpired
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class PanelRulesTest {
    private fun card(
        phase: SyncPhase,
        setup: SyncSetupState = SyncSetupState.Done,
        isDeletionOpen: Boolean = false,
        isExpired: Boolean = false,
        thingsToLookAt: Int? = 0,
    ) = panelStateCardOf(isDeletionOpen, isExpired, SyncStatus(phase, waitingChanges = 5), setup, 1.minutes, thingsToLookAt)

    private fun paused(pause: SyncPause) = SyncPhase.Paused(pause)

    private val postponed = SyncSetupState.NotNow(SetupObstacle.Offline)

    @Test
    fun oneCardForEachState() {
        assertEquals(PanelStateCard.Synced(1.minutes), card(SyncPhase.Synced))
        assertEquals(PanelStateCard.Syncing(5), card(SyncPhase.Syncing))
        assertEquals(PanelStateCard.Offline(5), card(SyncPhase.Offline))
        assertEquals(PanelStateCard.Paused, card(paused(SyncPause.WRITING_PAUSED)))
        assertEquals(PanelStateCard.Paused, card(paused(SyncPause.OTHER_ACCOUNT)))
        assertEquals(PanelStateCard.Expired(5), card(paused(SyncPause.SIGN_IN_EXPIRED)))
        assertEquals(PanelStateCard.UpdateNeeded(5), card(paused(SyncPause.APP_TOO_OLD)))
        assertEquals(PanelStateCard.DeletionOpen, card(paused(SyncPause.ACCOUNT_DELETED)))
        assertEquals(PanelStateCard.EmailNotConfirmed, card(paused(SyncPause.EMAIL_NOT_CONFIRMED)))
        assertEquals(PanelStateCard.NotStarted, card(SyncPhase.Off, postponed))
        assertNull(card(SyncPhase.Off))
    }

    private val terms = SyncSetupState.Asks(SyncSetupQuestion.AcceptTerms("uid"))
    private val termsAfterReplace = SyncSetupState.Asks(
        SyncSetupQuestion.AcceptTerms(
            accountUid = "uid",
            after = SyncSetupQuestion.DataOfOtherAccount("owner", "uid", ownerEmail = null, signedInEmail = null, unsentChanges = 1),
        ),
    )

    @Test
    fun theTermsHaveACardOfTheirOwn_butNotAfterReplace_whenClosingThePanelLeadsToTheOtherQuestion() {
        assertEquals(PanelStateCard.NotStarted, card(SyncPhase.Off, termsAfterReplace))
        assertEquals(PanelStateCard.TermsNotAccepted, card(SyncPhase.Off, terms))
        assertEquals(PanelStateCard.TermsNotAccepted, card(SyncPhase.Offline, terms))
    }

    @Test
    fun whatIsWorseComesBeforeTheTerms() {
        assertEquals(PanelStateCard.DeletionOpen, card(SyncPhase.Off, terms, isDeletionOpen = true))
        assertEquals(PanelStateCard.Expired(5), card(SyncPhase.Off, terms, isExpired = true))
        assertEquals(PanelStateCard.UpdateNeeded(5), card(paused(SyncPause.APP_TOO_OLD), terms))
        assertEquals(PanelStateCard.EmailNotConfirmed, card(paused(SyncPause.EMAIL_NOT_CONFIRMED), terms))
    }

    @Test
    fun syncNowIsNotOffered_whileOnlyTheTermsAreMissing() {
        fun canSyncNow(card: PanelStateCard) = previewPanel(card).canSyncNow

        assertEquals(true, canSyncNow(PanelStateCard.NotStarted))
        assertEquals(false, canSyncNow(PanelStateCard.TermsNotAccepted))
        assertEquals(false, canSyncNow(PanelStateCard.DeletionOpen))
    }

    @Test
    fun theWorstOneWins() {
        assertEquals(PanelStateCard.DeletionOpen, card(paused(SyncPause.APP_TOO_OLD), isDeletionOpen = true, isExpired = true))
        assertEquals(PanelStateCard.Expired(5), card(paused(SyncPause.APP_TOO_OLD), postponed, isExpired = true))
        assertEquals(PanelStateCard.UpdateNeeded(5), card(paused(SyncPause.APP_TOO_OLD), postponed))
        assertEquals(PanelStateCard.NotStarted, card(SyncPhase.Offline, postponed))
    }

    @Test
    fun syncedIsNotSaidWhileThereIsSomethingToLookAt_orTheListCannotBeRead_orTheFirstSyncRuns() {
        assertNull(card(SyncPhase.Synced, thingsToLookAt = 1))
        assertNull(card(SyncPhase.Synced, thingsToLookAt = null))
        val settingUp = SyncSetupState.SettingUp(FirstSyncProgress(SetupDirection.Download, persistentListOf()))
        assertEquals(PanelStateCard.Syncing(5), card(SyncPhase.Synced, settingUp))
    }

    private val refused =
        SyncNotice.NotAccepted(subject = rowKey, name = "Oral", evaluationName = null, isDeletion = false, code = "X")

    private fun deleted(id: Long, lostGrades: Int) =
        SyncNotice.DeletedElsewhere(
            id,
            rowKey,
            device = null,
            name = "Oral",
            evaluationName = null,
            lostGrades = lostGrades,
            otherLostChanges = 0,
        )

    private fun back(id: Long) =
        SyncNotice.ClassIsBack(id, rowKey, device = null, className = "9b", evaluationName = "Oral", wasDeletedHere = false)

    private fun changes(vararg notices: SyncNotice): List<SyncChange> = notices.toList().toImmutableList().toSyncChanges()

    @Test
    fun theLookCardCountsWhatIsNew() {
        assertNull(panelLookCardOf(emptyList(), isSynced = true))
        assertEquals(
            PanelLookCard(count = 2, saysSynced = true, isAboutOtherDevice = true),
            panelLookCardOf(changes(back(1), deleted(2, lostGrades = 3)), isSynced = true),
        )
    }

    @Test
    fun aRefusedRowIsNeitherSyncedNorAnotherDevicesDoing() {
        assertEquals(
            PanelLookCard(count = 2, saysSynced = false, isAboutOtherDevice = false),
            panelLookCardOf(changes(back(1), refused), isSynced = true),
        )
    }

    @Test
    fun aDeletionWhichCostNothingHereIsNotAnEditOfBoth() {
        assertEquals(false, panelLookCardOf(changes(back(1), deleted(2, lostGrades = 0)), isSynced = false)?.isAboutOtherDevice)
    }

    /** A third device can have deleted a rubric that this one never touched. */
    @Test
    fun aRubricThatIsBackIsAnEditOfBothOnlyIfItIsKnownWhereItWasDeleted() {
        val isAboutOtherDevice = DeletedWhere.entries.associateWith { deleted ->
            val rubricBack = SyncNotice.RubricIsBack(2, rowKey, device = null, rubricName = "Oral", evaluationName = "Test", deleted)
            panelLookCardOf(changes(back(1), rubricBack), isSynced = true)?.isAboutOtherDevice
        }

        assertEquals(mapOf(DeletedWhere.HERE to true, DeletedWhere.ELSEWHERE to true, DeletedWhere.UNKNOWN to false), isAboutOtherDevice)
    }

    @Test
    fun thePreviewOfAnExpiredSignInDoesNotAlsoSayThatTheSignInIsForgotten() {
        assertEquals(false, previewPanelExpired().account?.forgetsSignIn)
    }

    private fun device(id: String, name: String?, lastSeen: Long) = AccountDevice(id, name, DeviceKind.Computer, lastSeen)

    @Test
    fun thisDeviceHasItsLineAlsoBeforeItsEntryIsKnown() {
        val rows = panelDevicesOf(AccountDeviceList(own = null, others = persistentListOf()), panelNow)

        assertEquals(listOf(PanelDevice(isOwn = true, kind = null, name = null, seenAgo = null)), rows)
    }

    @Test
    fun thisDeviceIsFirstAndNow_howeverOldItsEntryIs_andTheOthersKeepTheirOrder() {
        val own = device("here", "  ", lastSeen = 0)
        val others = persistentListOf(
            device("b", "Laptop", lastSeen = panelNow.toEpochMilliseconds() + 30_000),
            device("a", null, lastSeen = panelNow.toEpochMilliseconds() - 90_000),
        )

        val rows = panelDevicesOf(AccountDeviceList(own, others), panelNow)

        assertEquals(
            listOf(
                PanelDevice(isOwn = true, kind = DeviceKind.Computer, name = null, seenAgo = null),
                PanelDevice(isOwn = false, kind = DeviceKind.Computer, name = "Laptop", seenAgo = (-30).seconds),
                PanelDevice(isOwn = false, kind = DeviceKind.Computer, name = null, seenAgo = 90.seconds),
            ),
            rows,
        )
    }
}
