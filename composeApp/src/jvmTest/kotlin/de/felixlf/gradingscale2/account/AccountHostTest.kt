package de.felixlf.gradingscale2.account

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
import kotlinx.coroutines.runBlocking
import org.koin.compose.KoinIsolatedContext
import org.koin.core.module.Module
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AccountHostTest {
    private val account = AccountProbes().apply { isExpired = true }
    private var slots: AccountSlots? = null
    private val leftScreens = mutableListOf<String>()
    private val openedRubrics = mutableListOf<String>()
    private val openedClasses = mutableListOf<String>()
    private val openedUris = mutableListOf<String>()
    private var isSettingsOpen by mutableStateOf(false)

    /** Instead of the real one, which would open a browser. */
    private val uriHandler = object : UriHandler {
        override fun openUri(uri: String) {
            openedUris += uri
        }
    }

    /** One run of the app; null while none runs. */
    private var process by mutableStateOf<Process?>(null)

    private class Process(modules: List<Module>, savedState: Map<String, List<Any?>>?) {
        val saveableStateRegistry = SaveableStateRegistry(restoredValues = savedState, canBeSaved = { true })

        /** loadModules, not modules(): the compiler plugin would ask for fakes of the whole app. */
        val koin = koinApplication().apply { koin.loadModules(modules) }
    }

    private fun switchedOn(savedState: Map<String, List<Any?>>? = null) = Process(listOf(account.entries, account.switchedOn), savedState)

    private fun switchedOff(savedState: Map<String, List<Any?>>? = null) =
        Process(listOf(accountTripwires, module { single { AccountFeatures(isEnabled = false) } }), savedState)

    private fun ComposeUiTest.start(started: Process) {
        process = started
        setContent {
            process?.let { running ->
                CompositionLocalProvider(
                    LocalSaveableStateRegistry provides running.saveableStateRegistry,
                    LocalUriHandler provides uriHandler,
                ) {
                    KoinIsolatedContext(running.koin) { Host() }
                }
            }
        }
        waitForIdle()
    }

    @Composable
    private fun Host() = AccountHost(
        leaveScreens = { leftScreens += "start over" },
        closeScreens = { leftScreens += "close screens" },
        onOpenRubric = { openedRubrics += it },
        onOpenClass = { openedClasses += it },
        onCloseSettings = { isSettingsOpen = false },
        isSettingsOpen = isSettingsOpen,
    ) { handedOver ->
        slots = handedOver
        Column {
            handedOver?.settingsMark?.invoke()
            handedOver?.settingsRow?.invoke()
            handedOver?.expiredNotice?.invoke(Modifier)
        }
    }

    /** Ends the process and starts another one with what it saved. */
    private fun ComposeUiTest.reopen(next: (Map<String, List<Any?>>) -> Process) {
        val savedState = runOnIdle { checkNotNull(process).saveableStateRegistry.performSave() }
        process = null
        waitForIdle()
        process = next(savedState)
        waitForIdle()
    }

    private fun ComposeUiTest.tap(tag: String) {
        onNodeWithTag(tag).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.assertWindows(count: Int) = onAllNodesWithTag(AccountProbes.WINDOW).assertCountEquals(count)

    @Test
    fun withTheSwitchOff_nothingIsHandedOverAndNothingIsAskedFor() = runComposeUiTest {
        start(switchedOff())

        assertNull(slots)
        assertWindows(0)
    }

    @Test
    fun withTheSwitchOff_aSavedOpenWindowStaysClosed() = runComposeUiTest {
        start(switchedOn())
        tap(AccountProbes.NOTICE)
        var savedState: Map<String, List<Any?>> = emptyMap()

        reopen {
            savedState = it
            switchedOff(it)
        }

        assertNull(slots)
        assertWindows(0)
        // The same state does open it with the switch on, so it is the switch that keeps it closed.
        reopen { switchedOn(savedState) }
        assertWindows(1)
    }

    @Test
    fun thePanel_canLeaveTheScreensBeforeItRemovesTheData() = runComposeUiTest {
        start(switchedOn())
        tap(AccountProbes.SETTINGS_ROW)
        assertEquals(emptyList<String>(), leftScreens)

        runBlocking { account.leaveScreens() }

        assertEquals(listOf("start over"), leftScreens)
        assertOnlyWindow(AccountProbes.PANEL)
    }

    @Test
    fun withTheSwitchOn_theRowOpensThePanelAndTheNoticeTheSignInWindow() = runComposeUiTest {
        start(switchedOn())
        assertNotNull(slots)
        assertOnlyWindow("none")

        listOf(
            AccountProbes.SETTINGS_ROW to AccountProbes.PANEL,
            AccountProbes.NOTICE to AccountProbes.WINDOW,
        ).forEachIndexed { index, (entry, window) ->
            tap(entry)
            assertOnlyWindow(window)
            assertEquals(index + 1, account.createdWindows)

            dismiss()
            assertOnlyWindow("none")
        }
    }

    @Test
    fun eachWayOfThePanel_replacesItByOneWindow() = runComposeUiTest {
        account.isSharingAvailable = true
        start(switchedOn())
        listOf<Pair<PanelCallbacks.() -> Unit, String>>(
            Pair({ onSignInAgain() }, AccountProbes.WINDOW),
            Pair({ onDeleteAccount() }, AccountProbes.DELETE_WINDOW),
            Pair({ onShowSyncChanges() }, AccountProbes.SYNC_CHANGES),
            Pair({ onSignInMethods() }, AccountProbes.METHODS),
            Pair({ checkNotNull(onMySharedItems)() }, AccountProbes.SHARED),
        ).forEach { (way, window) ->
            tap(AccountProbes.SETTINGS_ROW)
            assertOnlyWindow(AccountProbes.PANEL)

            runOnIdle { account.panel.way() }
            waitForIdle()
            assertOnlyWindow(window)

            dismiss()
            assertOnlyWindow("none")
        }
    }

    @Test
    fun theSharedItems_areOfferedOnlyWithSharing_byThePanelAndTheSignInWindow() = runComposeUiTest {
        start(switchedOn())
        tap(AccountProbes.SETTINGS_ROW)
        assertNull(account.panel.onMySharedItems)
        dismiss()
        tap(AccountProbes.NOTICE)
        assertNull(account.showSharedFromSignIn)
    }

    @Test
    fun withSharing_theSignInWindowLeadsToTheSharedItems() = runComposeUiTest {
        account.isSharingAvailable = true
        start(switchedOn())
        tap(AccountProbes.NOTICE)

        runOnIdle { checkNotNull(account.showSharedFromSignIn)() }
        waitForIdle()

        assertOnlyWindow(AccountProbes.SHARED)
    }

    /** The desktop can always lead to its download page. */
    @Test
    fun thePanelIsHandedAWayToUpdate() = runComposeUiTest {
        start(switchedOn())
        tap(AccountProbes.SETTINGS_ROW)

        runOnIdle { checkNotNull(account.panel.onUpdate)() }
        waitForIdle()

        assertEquals(listOf("https://felix-leyva.github.io/gradingscale2/download"), openedUris)
        assertOnlyWindow(AccountProbes.PANEL)
    }

    @Test
    fun withTheSwitchOn_onlyTheDeletionStartsTheAppOver() = runComposeUiTest {
        start(switchedOn())
        tap(AccountProbes.SETTINGS_ROW)
        runOnIdle { account.panel.onDeleteAccount() }
        waitForIdle()

        runBlocking {
            account.leaveScreensOfFirstSync()
            account.leaveScreens()
        }

        assertEquals(listOf("close screens", "start over"), leftScreens)
    }

    /** With the switch off the tripwire of the use case fails the first test above. */
    @Test
    fun withTheSwitchOn_theHandOverOfSharesStartsOnceForEachStart() = runComposeUiTest {
        start(switchedOn())
        tap(AccountProbes.SETTINGS_ROW)
        assertEquals(1, account.startedHandOvers)
        assertEquals(1, account.startedAnnouncements)

        reopen(::switchedOn)

        assertEquals(2, account.startedHandOvers)
        assertEquals(2, account.startedAnnouncements)
    }

    @Test
    fun withTheSwitchOn_aSecondTapOpensNoSecondWindow() = runComposeUiTest {
        start(switchedOn())

        tap(AccountProbes.SETTINGS_ROW)
        tap(AccountProbes.SETTINGS_ROW)
        tap(AccountProbes.NOTICE)

        assertOnlyWindow(AccountProbes.PANEL)
        assertEquals(1, account.createdWindows)
    }

    @Test
    fun withTheSwitchOn_anOpenWindowComesBackAfterTheProcessEnded_andAClosedOneDoesNot() = runComposeUiTest {
        start(switchedOn())
        reopen(::switchedOn)
        assertWindows(0)

        tap(AccountProbes.NOTICE)
        reopen(::switchedOn)

        assertWindows(1)
    }

    /** The desktop can always lead to its download page, so the notice gets a way to update here. */
    @Test
    fun theNoticeIsHandedAWayToUpdate() = runComposeUiTest {
        account.isExpired = false
        account.isUpdateNeeded = true
        start(switchedOn())

        tap(AccountProbes.UPDATE_NOTICE)

        assertEquals(1, account.updates)
        assertEquals(listOf("https://felix-leyva.github.io/gradingscale2/download"), openedUris)
    }

    private fun ComposeUiTest.assertOnlyWindow(tag: String) = AccountProbes.WINDOWS.forEach {
        onAllNodesWithTag(it).assertCountEquals(if (it == tag) 1 else 0)
    }

    private fun ComposeUiTest.dismiss() {
        runOnIdle { account.dismissWindow() }
        waitForIdle()
    }

    private fun ComposeUiTest.openSyncChanges() {
        tap(AccountProbes.SETTINGS_ROW)
        runOnIdle { account.panel.onShowSyncChanges() }
        waitForIdle()
    }

    @Test
    fun oneWindowIsOpenAtATime_andEachCanLeadToTheOther() = runComposeUiTest {
        start(switchedOn())
        tap(AccountProbes.NOTICE)

        runOnIdle { account.askForDeletion() }
        waitForIdle()
        assertOnlyWindow(AccountProbes.DELETE_WINDOW)
        // Closed during a call it is hidden but still open: another window must not cut the call off.
        tap(AccountProbes.SETTINGS_ROW)
        assertOnlyWindow(AccountProbes.DELETE_WINDOW)

        runOnIdle { account.askForSignIn() }
        waitForIdle()
        assertOnlyWindow(AccountProbes.WINDOW)
    }

    @Test
    fun theWindowOfTheFirstSyncWaitsWhileAnotherAccountWindowIsOpen() = runComposeUiTest {
        start(switchedOn())
        assertEquals(true, account.isFirstSyncAllowed)

        tap(AccountProbes.SETTINGS_ROW)
        assertEquals(false, account.isFirstSyncAllowed)
        runOnIdle { account.panel.onDeleteAccount() }
        waitForIdle()
        assertEquals(false, account.isFirstSyncAllowed)
        assertEquals(true, account.isAccountWindowKnownToFirstSync)

        runOnIdle { account.dismissWindow() }
        waitForIdle()
        assertEquals(true, account.isFirstSyncAllowed)
        assertEquals(false, account.isAccountWindowKnownToFirstSync)
    }

    @Test
    fun theWindowOfTheFirstSyncWaitsWhileTheSettingsAreOpen() = runComposeUiTest {
        start(switchedOn())
        assertEquals(true, account.isFirstSyncAllowed)

        isSettingsOpen = true
        waitForIdle()
        assertEquals(false, account.isFirstSyncAllowed)
        // Closing them must not bring back a question that was put off.
        assertEquals(false, account.isAccountWindowKnownToFirstSync)

        isSettingsOpen = false
        waitForIdle()
        assertEquals(true, account.isFirstSyncAllowed)
    }

    /**
     * The settings stay until the panel is on screen (#472), and the panel is open by then, so nothing that waits for the
     * settings to close gets in between.
     */
    @Test
    fun theRow_opensThePanelAndThenClosesTheSettings_withoutAMomentBetween() = runComposeUiTest {
        start(switchedOn())
        isSettingsOpen = true
        waitForIdle()
        askAboutDeletedAccount()
        account.firstSyncAllowedEver.clear()

        tap(AccountProbes.SETTINGS_ROW)

        assertOnlyWindow(AccountProbes.PANEL)
        assertTrue(isSettingsOpen)
        tap(AccountProbes.SETTINGS_ROW)
        assertTrue(isSettingsOpen, "a second tap while the panel is on its way changes nothing")
        runOnIdle { checkNotNull(account.takeOverOfPanel)() }
        waitForIdle()
        assertFalse(isSettingsOpen)
        assertNull(account.takeOverOfPanel)
        assertFalse(true in account.firstSyncAllowedEver)
        // The question still waits, for the panel now.
        dismiss()
        assertOnlyWindow(AccountProbes.DELETE_WINDOW)
    }

    /** The panel hands over to another window before it drew anything, as for a teacher who is signed out. */
    @Test
    fun theSettingsStayWhileThePanelHandsOn_andCloseWhenNothingIsLeftToOpen() = runComposeUiTest {
        start(switchedOn())
        isSettingsOpen = true
        waitForIdle()

        tap(AccountProbes.SETTINGS_ROW)
        runOnIdle { account.panel.onSignInAgain() }
        waitForIdle()
        assertOnlyWindow(AccountProbes.WINDOW)
        assertTrue(isSettingsOpen)

        dismiss()
        assertOnlyWindow("none")
        assertFalse(isSettingsOpen)
    }

    @Test
    fun theDeletionNoticeOpensTheDeleteWindow_whichComesBackAfterTheProcessEnded() = runComposeUiTest {
        account.isExpired = false
        account.isDeletionOpen = true
        start(switchedOn())
        assertEquals(1, account.resumedDeletions)

        tap(AccountProbes.DELETION_NOTICE)
        assertOnlyWindow(AccountProbes.DELETE_WINDOW)
        reopen(::switchedOn)

        assertOnlyWindow(AccountProbes.DELETE_WINDOW)
        assertEquals(2, account.resumedDeletions)
        runOnIdle { account.dismissWindow() }
        waitForIdle()
        onAllNodesWithTag(AccountProbes.DELETE_WINDOW).assertCountEquals(0)
    }

    @Test
    fun theListOfWhatSyncChanged_takesThePlaceOfThePanel_andComesBack() = runComposeUiTest {
        start(switchedOn())

        openSyncChanges()
        assertOnlyWindow(AccountProbes.SYNC_CHANGES)
        reopen(::switchedOn)

        assertOnlyWindow(AccountProbes.SYNC_CHANGES)
        runOnIdle { account.dismissWindow() }
        waitForIdle()
        assertOnlyWindow("none")
    }

    @Test
    fun itsActionsCloseTheListBeforeTheyLeadOn() = runComposeUiTest {
        start(switchedOn())
        openSyncChanges()

        runOnIdle { account.openClass("k") }
        waitForIdle()
        assertOnlyWindow("none")
        assertEquals(listOf("k"), openedClasses)

        openSyncChanges()
        runOnIdle { account.openRubric("r") }
        waitForIdle()
        assertOnlyWindow("none")
        assertEquals(listOf("r"), openedRubrics)
    }

    @Test
    fun withTheSwitchOff_aSavedOpenListStaysClosed() = runComposeUiTest {
        start(switchedOn())
        openSyncChanges()

        reopen { switchedOff(it) }

        assertNull(slots)
        assertOnlyWindow("none")
    }

    private fun ComposeUiTest.askAboutDeletedAccount() {
        account.unfinishedDeletion = UnfinishedDeletion.LocalData("teacher", isDeletedElsewhere = true)
        account.questions.tryEmit(Unit)
        waitForIdle()
    }

    private fun ComposeUiTest.assertDeleteWindows(count: Int) =
        onAllNodesWithTag(AccountProbes.DELETE_WINDOW).assertCountEquals(count)

    @Test
    fun anAccountDeletedElsewhere_opensTheQuestionOnceForEach() = runComposeUiTest {
        start(switchedOn())
        assertDeleteWindows(0)

        askAboutDeletedAccount()
        assertDeleteWindows(1)
        runOnIdle { account.dismissWindow() }
        assertDeleteWindows(0)

        askAboutDeletedAccount()
        assertDeleteWindows(1)
    }

    @Test
    fun thatQuestion_waitsUntilTheOpenWindowIsClosed() = runComposeUiTest {
        start(switchedOn())
        tap(AccountProbes.NOTICE)
        askAboutDeletedAccount()
        assertWindows(1)
        assertDeleteWindows(0)

        runOnIdle { account.dismissWindow() }
        assertWindows(0)
        assertDeleteWindows(1)
    }

    @Test
    fun thatQuestion_waitsForTheWindowOfTheFirstSync() = runComposeUiTest {
        start(switchedOn())
        account.isFirstSyncShowing = true
        waitForIdle()
        askAboutDeletedAccount()
        assertDeleteWindows(0)

        account.isFirstSyncShowing = false
        waitForIdle()
        assertDeleteWindows(1)
    }

    @Test
    fun thatQuestion_waitsUntilTheSettingsAreClosed() = runComposeUiTest {
        start(switchedOn())
        isSettingsOpen = true
        waitForIdle()
        askAboutDeletedAccount()
        assertDeleteWindows(0)

        isSettingsOpen = false
        waitForIdle()
        assertDeleteWindows(1)
    }

    @Test
    fun thatQuestion_isNotAskedAgainAfterAWindowThatLedToIt() = runComposeUiTest {
        start(switchedOn())
        tap(AccountProbes.SETTINGS_ROW)
        askAboutDeletedAccount()
        runOnIdle { account.panel.onDeleteAccount() }
        waitForIdle()
        assertDeleteWindows(1)

        runOnIdle { account.dismissWindow() }
        assertDeleteWindows(0)
    }

    @Test
    fun thatQuestion_takenBackByASignIn_doesNotOpenAfterTheSignInWindow() = runComposeUiTest {
        start(switchedOn())
        tap(AccountProbes.NOTICE)
        askAboutDeletedAccount()

        account.unfinishedDeletion = null
        runOnIdle { account.dismissWindow() }
        assertWindows(0)
        assertDeleteWindows(0)

        // What was taken back is forgotten, but a later question is a new one.
        askAboutDeletedAccount()
        assertDeleteWindows(1)
    }

    @Test
    fun thatQuestion_answeredInTheOpenDeleteWindow_doesNotOpenItAgain() = runComposeUiTest {
        account.isDeletionOpen = true
        start(switchedOn())
        tap(AccountProbes.DELETION_NOTICE)
        askAboutDeletedAccount()
        assertDeleteWindows(1)

        account.unfinishedDeletion = null
        runOnIdle { account.dismissWindow() }
        assertDeleteWindows(0)
    }

    @Test
    fun anotherUnfinishedDeletion_doesNotOpenByItselfInPlaceOfThatQuestion() = runComposeUiTest {
        start(switchedOn())
        tap(AccountProbes.NOTICE)
        askAboutDeletedAccount()

        account.unfinishedDeletion = UnfinishedDeletion.LocalData("teacher", isDeletedElsewhere = false)
        runOnIdle { account.dismissWindow() }
        assertDeleteWindows(0)
    }
}
