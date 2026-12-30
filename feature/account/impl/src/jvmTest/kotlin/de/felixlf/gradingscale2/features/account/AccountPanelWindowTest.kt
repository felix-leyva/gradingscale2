package de.felixlf.gradingscale2.features.account

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import arrow.core.left
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.FakeSyncService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.features.account.panel.AccountPanelViewModel
import de.felixlf.gradingscale2.features.account.panel.AccountPanelWindow
import de.felixlf.gradingscale2.features.account.panel.PanelLinks
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The account sheet, and beside a rail the panel. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class AccountPanelWindowTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val service = FakeAccountService(
        AccountSession.SignedIn(testAccount(email = "ana@example.com"), survivesRestart = true),
    )
    private var isOpen by mutableStateOf(true)
    private val ways = mutableListOf<String>()

    private fun link(name: String): () -> Unit = {
        ways += name
        isOpen = false
    }

    private fun ComposeUiTest.showPanel(viewModel: AccountPanelViewModel = panelViewModel(service), railWidth: Dp? = null) {
        setContent {
            AppTheme {
                if (isOpen) {
                    AccountPanelWindow(
                        railWidth = railWidth,
                        onDismiss = link("dismiss"),
                        links = PanelLinks(
                            onSignInAgain = link("signIn"),
                            onDeleteAccount = link("delete"),
                            onShowSyncChanges = link("changes"),
                            onSignInMethods = link("methods"),
                            onSettings = link("settings"),
                            onMySharedItems = link("shared"),
                        ),
                        leaveScreens = {},
                        viewModel = viewModel,
                    )
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.tap(text: String) {
        onNodeWithText(text).performScrollTo().performClick()
        waitForIdle()
    }

    @Test
    fun onAPhone_itIsASheetWithTheAccountAndItsSync() = runComposeUiTest {
        showPanel()

        onNode(isDialog()).assertExists()
        listOf("ana@example.com", "Everything is synced", "This device", "My shared items", "Ways to sign in", "Sync now")
            .forEach { onNodeWithText(it).assertExists() }
        onNodeWithText("What sync changed").assertDoesNotExist()
    }

    @Test
    fun besideARail_itIsAPanel() = runComposeUiTest {
        showPanel(railWidth = 80.dp)

        onNode(isPopup()).assertExists()
        onNode(isDialog()).assertDoesNotExist()
        onNodeWithText("ana@example.com").assertExists()
    }

    private fun ComposeUiTest.boundsOf(text: String) = onNodeWithText(text).getBoundsInRoot()

    @Test
    fun besideARail_theButtonsStandSideBySideAndToTheLeft() = runComposeUiTest {
        showPanel(railWidth = 80.dp)

        val syncNow = boundsOf("Sync now")
        val signOut = boundsOf("Sign out of this device")
        val delete = boundsOf("Delete account and online copy…")

        assertTrue(syncNow.right <= signOut.left, "$syncNow beside $signOut")
        assertTrue(signOut.top < syncNow.bottom && syncNow.top < signOut.bottom, "$syncNow beside $signOut")
        assertEquals(syncNow.left, delete.left)
        assertTrue(delete.top >= syncNow.bottom)
    }

    @Test
    fun besideARail_signOutStaysWhereItIs_whileSyncNowSpins() = runComposeUiTest {
        showPanel(railWidth = 80.dp)
        val before = boundsOf("Sign out of this device")

        tap("Sync now")

        onNodeWithContentDescription("Please wait", useUnmergedTree = true).assertExists()
        assertEquals(before, boundsOf("Sign out of this device"))
    }

    @Test
    fun besideARail_aLinkAloneStartsWhereTheContentDoes() = runComposeUiTest {
        service.session.value = AccountSession.SignInExpired(testAccount(email = "ana@example.com"))

        showPanel(railWidth = 80.dp)

        fun leftOf(text: String) = onNodeWithText(text, useUnmergedTree = true).getBoundsInRoot().left
        assertEquals(leftOf("DEVICES IN THIS ACCOUNT"), leftOf("Sign out of this device"))
    }

    @Test
    fun onAPhone_theButtonsAreStacked() = runComposeUiTest {
        showPanel()

        assertTrue(boundsOf("Sign out of this device").top >= boundsOf("Sync now").bottom)
        assertTrue(boundsOf("Delete account and online copy…").top >= boundsOf("Sign out of this device").bottom)
    }

    @Test
    fun eachWayOnAnswersOnce_insteadOfADismissal() = runComposeUiTest {
        val viewModels = List(4) { panelViewModel(service) }
        var shown by mutableStateOf(0)
        setContent {
            AppTheme {
                if (isOpen) {
                    AccountPanelWindow(
                        railWidth = null,
                        onDismiss = link("dismiss"),
                        links = PanelLinks(
                            onDeleteAccount = link("delete"),
                            onSignInMethods = link("methods"),
                            onSettings = link("settings"),
                            onMySharedItems = link("shared"),
                        ),
                        leaveScreens = {},
                        viewModel = viewModels[shown],
                    )
                }
            }
        }
        waitForIdle()

        listOf("My shared items", "Ways to sign in", "Settings", "Delete account and online copy…").forEachIndexed { index, text ->
            shown = index
            isOpen = true
            waitForIdle()
            tap(text)
        }

        assertEquals(listOf("shared", "methods", "settings", "delete"), ways)
    }

    @Test
    fun theSettings_areTheLastRow_alsoWhenTheSignInHasExpired() = runComposeUiTest {
        showPanel()
        assertTrue(boundsOf("Settings").top >= boundsOf("Ways to sign in").bottom)

        service.session.value = AccountSession.SignInExpired(testAccount(email = "ana@example.com"))
        waitForIdle()

        onNodeWithText("Ways to sign in").assertDoesNotExist()
        assertTrue(boundsOf("Settings").top >= boundsOf("My shared items").bottom)
        tap("Settings")
        assertEquals(listOf("settings"), ways)
    }

    @Test
    fun theQuestionBeforeSigningOut_doesNotLeadToTheSettings() = runComposeUiTest {
        showPanel()
        onNodeWithText("Settings").assertExists()

        tap("Sign out of this device")

        onNodeWithText("Ways to sign in").assertDoesNotExist()
        onNodeWithText("Settings").assertDoesNotExist()
    }

    @Test
    fun whereTheSignInWindowBelongs_nothingIsDrawnAndItIsAskedFor() = runComposeUiTest {
        service.session.value = AccountSession.SignedOut

        showPanel()

        onNode(isDialog()).assertDoesNotExist()
        assertEquals(listOf("signIn"), ways)
    }

    @Test
    fun signingOut_asksFirstAndClosesAfterTheCall() = runComposeUiTest {
        showPanel()
        tap("Sign out of this device")
        onNodeWithText("Sign out of this device?").assertExists()
        onNodeWithText("Keep the data on this device").assertExists()
        tap("Stay signed in")
        onNodeWithText("Sync now").assertExists()
        assertEquals(emptyList(), service.calls.filter { it == "signOut" })

        tap("Sign out of this device")
        val call = CompletableDeferred<Unit>().also { service.gate = it }
        tap("Sign out")
        onNodeWithContentDescription("Please wait", useUnmergedTree = true).assertExists()
        onNode(isDialog()).performMouseInput { click(Offset(2f, 2f)) }
        waitForIdle()
        assertEquals(emptyList(), ways)

        call.complete(Unit)
        waitForIdle()

        assertEquals(listOf("dismiss"), ways)
        assertEquals(AccountSession.SignedOut, service.session.value)
    }

    @Test
    fun aSignOutWhichDidNotWork_saysSo() = runComposeUiTest {
        service.signOutResult = AccountError.Unexpected("sign_out").left()
        showPanel()
        tap("Sign out of this device")

        tap("Sign out")

        onNodeWithText("Signing out did not work. Try again.").assertExists()
        assertEquals(emptyList(), ways)
    }

    @Test
    fun syncNow_asksForARoundAndTakesNoSecondTap() = runComposeUiTest {
        val sync = FakeSyncService()
        showPanel(panelViewModel(service, sync = sync))

        tap("Sync now")

        assertEquals(2, sync.requestedRounds, "one of them for the opening")
        onNodeWithText("Sync now").assertDoesNotExist()
        onNodeWithContentDescription("Please wait", useUnmergedTree = true).assertExists()
    }

    @Test
    fun anExpiredSignIn_leadsToSigningInAgain_andOffersNoAccountActions() = runComposeUiTest {
        service.session.value = AccountSession.SignInExpired(testAccount(email = "ana@example.com"))
        showPanel()

        listOf("Ways to sign in", "Sync now", "Delete account and online copy…").forEach { onNodeWithText(it).assertDoesNotExist() }
        onNodeWithText("Sign out of this device").assertExists()
        tap("Sign in again")

        assertEquals(listOf("signIn"), ways)
    }

    @Test
    fun theNumberOfSharedItems_showsWhenTheServerHasAnswered() = runComposeUiTest {
        val deletion = DeletionFakes(service, calls = mutableListOf()).apply {
            offersSharing = true
            shared = DeletionFakes.sharedItems(2)
        }

        showPanel(panelViewModel(service, deletion))

        onNodeWithText("2", useUnmergedTree = true).assertExists()
    }
}
