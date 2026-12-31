package de.felixlf.gradingscale2.features.account

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import arrow.core.None
import arrow.core.Some
import arrow.core.left
import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.unfinishedAccount
import de.felixlf.gradingscale2.entities.features.account.delete.signedInWith
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.ConfirmSignInError
import de.felixlf.gradingscale2.entities.models.account.SharesChoice
import de.felixlf.gradingscale2.entities.usecases.account.DeleteAccountProblem
import de.felixlf.gradingscale2.entities.usecases.account.LocalDataOwner
import de.felixlf.gradingscale2.entities.usecases.account.LocalDeletionResult
import de.felixlf.gradingscale2.entities.usecases.account.UnfinishedDeletion
import de.felixlf.gradingscale2.features.account.delete.DeleteAccountWindow
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class DeleteAccountWindowTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private var service = signedInWith()
    private var deletion = DeletionFakes(service)
    private var dismissals = 0
    private var signIns = 0

    private fun ComposeUiTest.showWindow() {
        val viewModel = deleteAccountViewModel(service, deletion)
        setContent {
            AppTheme {
                DeleteAccountWindow(
                    onDismiss = { dismissals++ },
                    onSignIn = { signIns++ },
                    leaveScreens = { service.calls += "screens left" },
                    viewModel = viewModel,
                )
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.tap(text: String) {
        onNodeWithText(text).performScrollTo().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.clickScrim() {
        onNode(isDialog()).performMouseInput { click(Offset(2f, 2f)) }
        waitForIdle()
    }

    private fun ComposeUiTest.typePassword() {
        onNode(hasSetTextAction()).performTextInput("secret123")
        waitForIdle()
    }

    private val isRadioButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)

    @Test
    fun theChoice_isAGroupOfRadioButtonsWithKeepPreselected() = runComposeUiTest {
        showWindow()

        onNodeWithText("Keep the data on this device").assert(isRadioButton).assertIsSelected()
        onNodeWithText("Remove it from this device too").assert(isRadioButton).assertIsNotSelected()
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)).assertCountEquals(1)
    }

    /** Data that was never synced has no online copy, so the sentence about it must not count it. */
    @Test
    fun theCounts_belongToTheOnlineCopyOnlyIfTheDataIsOfThisAccount() = listOf(
        LocalDataOwner.ThisAccount to listOf("the online copy for all your devices: 3 rubrics, 1 class, 25 students.", "Nothing is left."),
        LocalDataOwner.NoAccount to listOf(
            "the online copy for all your devices. It",
            "This also deletes: 3 rubrics, 1 class, 25 students. Nothing is left.",
        ),
    ).forEach { (owner, texts) ->
        deletion.overview = Some(DeletionFakes.overviewOf(owner))
        runComposeUiTest {
            showWindow()
            texts.forEach { onNodeWithText(it, substring = true).assertExists() }
        }
    }

    /** The scales come first, also when the teacher made nothing else. */
    @Test
    fun theTeachersOwnGradeScales_areNamedWithWhatARemovalTakes() = listOf(
        DeletionFakes.overviewOf(LocalDataOwner.ThisAccount, ownScales = 5) to "5 grade scales, 3 rubrics, 1 class, 25 students.",
        DeletionFakes.overviewOf(LocalDataOwner.NoAccount, rubrics = 0, classes = 0, students = 0, ownScales = 1) to
            "This also deletes: 1 grade scale. Nothing is left.",
    ).forEach { (overview, text) ->
        deletion.overview = Some(overview)
        runComposeUiTest {
            showWindow()

            onNodeWithText(text, substring = true).assertExists()
        }
    }

    @Test
    fun dataLeftByADeletedAccount_namesTheGradeScales() = runComposeUiTest {
        deletion.unfinished = UnfinishedDeletion.LocalData("earlier")
        deletion.overview = Some(
            DeletionFakes.overviewOf(LocalDataOwner.NoAccount, rubrics = 0, classes = 0, students = 0, ownScales = 2),
        )
        showWindow()

        onNodeWithText("there are still 2 grade scales", substring = true).assertExists()
    }

    /** The calculator is not synced and is in no count, so every offer to remove names it (#405). */
    @Test
    fun theRemovalChoice_saysThatTheCalculatorIsEmptied() = listOf(null, unfinishedAccount(canCancel = true)).forEach { unfinished ->
        deletion.unfinished = unfinished
        runComposeUiTest {
            showWindow()

            onNodeWithText("Remove it from this device too")
                .assert(hasText("Nothing is left. The weighted calculator is emptied too.", substring = true))
        }
    }

    @Test
    fun dataLeftByADeletedAccount_saysThatTheCalculatorIsEmptied() = runComposeUiTest {
        deletion.unfinished = UnfinishedDeletion.LocalData("earlier")
        showWindow()

        onNodeWithText("The weighted calculator is emptied too.").assertExists()
    }

    /** Without a removal to offer, nothing is said about what one would take. */
    @Test
    fun dataThatCannotBeRead_offersNoRemoval_andDoesNotNameTheCalculator() = runComposeUiTest {
        deletion.unfinished = UnfinishedDeletion.LocalData("earlier")
        deletion.overview = None
        showWindow()

        onNodeWithText("Try again").assertExists()
        onNodeWithText("weighted calculator", substring = true).assertDoesNotExist()
    }

    @Test
    fun removing_closesTheScreensFirst_thenSaysWhatHappened() = runComposeUiTest {
        showWindow()
        tap("Remove it from this device too")
        typePassword()
        service.calls.clear()

        tap("Delete account")

        assertEquals(listOf("delete removes=true proof=password secret123", "screens left", "local removes=true"), service.calls)
        onNodeWithText("Your account was deleted").assertExists()
        assertEquals(0, dismissals)
        tap("Close")
        assertEquals(1, dismissals)
    }

    @Test
    fun aWrongPassword_isToldUnderTheField_withoutLosingIt() = runComposeUiTest {
        deletion.deleteResult = DeleteAccountProblem.NotStarted(ConfirmSignInError.Failed(AccountError.WrongCredentials)).left()
        showWindow()
        typePassword()

        tap("Delete account")

        onNodeWithText("The password is not correct. Nothing has changed.", useUnmergedTree = true).assertExists()
        assertEquals(9, onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsProperties.EditableText].length)
    }

    @Test
    fun aWindowClosedDuringTheCall_hidesAtOnceAndAnswersWhenItIsOver() = runComposeUiTest {
        service = signedInWith(AccountProvider.Google)
        deletion = DeletionFakes(service)
        val gate = CompletableDeferred<Unit>().also { deletion.deleteGate = it }
        showWindow()
        tap("Remove it from this device too")
        tap("Confirm with Google and delete")

        clickScrim()
        onNodeWithText("Delete your account?").assertDoesNotExist()
        assertEquals(0, dismissals)
        gate.complete(Unit)
        waitForIdle()

        assertEquals(1, dismissals)
        assertTrue("local removes=true" !in service.calls)
    }

    /** Another teacher is signed in over the data of a deleted account; their own account still exists. */
    @Test
    fun dataOfAnEarlierAccount_neverReadsAsTheDeletionOfTheOwnOne() = runComposeUiTest {
        deletion.unfinished = UnfinishedDeletion.LocalData("earlier")
        deletion.localResult = LocalDeletionResult.Failed
        showWindow()
        onNodeWithText("An account used here earlier was deleted. On this device there are still", substring = true).assertExists()
        onNodeWithText("Your account was deleted", substring = true).assertDoesNotExist()

        tap("Keep the data")
        onNodeWithText("An account used here earlier was deleted").assertExists()
        onNodeWithText("Your account was deleted", substring = true).assertDoesNotExist()
        deletion.localResult = LocalDeletionResult.Done
        tap("Try again")
        onNodeWithText("The data stays on this device").assertExists()
        deletion.unfinished = null
        tap("Delete account and online copy…")

        onNodeWithText("Delete your account?").assertExists()
    }

    @Test
    fun aLostSignIn_offersToSignInAgain_insteadOfADismissal() = runComposeUiTest {
        service = FakeAccountService()
        deletion = DeletionFakes(service).apply { unfinished = UnfinishedDeletion.SignInLost("uid-1") }
        showWindow()

        tap("Sign in again")

        assertEquals(1, signIns)
        assertEquals(0, dismissals)
    }

    @Test
    fun anUnfinishedDeletion_claimsAboutUndoingOnlyWhatIsKnown() = listOf(
        Triple(true, "Deleting was started. Nothing syncs until it is finished.", true),
        Triple(false, "Deleting was started and cannot be undone. Nothing syncs until it is finished.", false),
        Triple(null, "Deleting was started. Nothing syncs until it is finished.", false),
    ).forEach { (canCancel, body, offersCancel) ->
        runComposeUiTest {
            deletion.unfinished = unfinishedAccount(canCancel = canCancel)
            showWindow()

            onNodeWithText(body).assertExists()
            onAllNodes(hasText("Cancel deletion")).assertCountEquals(if (offersCancel) 1 else 0)
        }
    }

    @Test
    fun aSignInThatIsOver_takesThePlaceOfTheProof() = runComposeUiTest {
        deletion.deleteResult = DeleteAccountProblem.NotStarted(ConfirmSignInError.Failed(AccountError.SessionExpired)).left()
        showWindow()
        typePassword()
        tap("Delete account")

        onAllNodes(hasSetTextAction()).assertCountEquals(0)
        tap("Sign in again")
        assertEquals(1, signIns)
    }

    /** A screen reader hears the box, its state and the warning as one thing. */
    @Test
    fun theSharedItems_areOneTickedCheckboxWithItsWarning() = runComposeUiTest {
        deletion.offersSharing = true
        deletion.shared = DeletionFakes.sharedItems(2)
        deletion.deleteResult = DeleteAccountProblem.NotStored.left()
        showWindow()
        val box = onNodeWithText("Also stop sharing my 2 items")

        box.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
            .assert(hasText("Items left online cannot be removed in the app later. Imported copies stay."))
            .assertIsOn()
        tap("Also stop sharing my 2 items")

        box.assertIsOff()
        typePassword()
        tap("Delete account")
        assertEquals(listOf<SharesChoice>(SharesChoice.Keep), deletion.sentShares)
    }

    @Test
    fun nothingToAsk_closesByItself() = runComposeUiTest {
        service = FakeAccountService()
        deletion = DeletionFakes(service)

        showWindow()

        assertEquals(1, dismissals)
    }

    private fun deletedElsewhere(hasOldAppData: Boolean = false) {
        service = FakeAccountService(AccountSession.SignedOut)
        deletion = DeletionFakes(service).apply {
            unfinished = UnfinishedDeletion.LocalData("uid-1", isDeletedElsewhere = true)
            overview = Some(DeletionFakes.overviewOf(LocalDataOwner.ThisAccount).copy(hasOldAppData = hasOldAppData))
        }
    }

    @Test
    fun anAccountDeletedElsewhere_asksWithKeepPreselected() = runComposeUiTest {
        deletedElsewhere()
        showWindow()

        onNodeWithText("Your account was deleted").assertExists()
        onNodeWithText("It was deleted on another device. This device no longer syncs. What is on it is still here.").assertExists()
        onNodeWithText("Keep the data on this device").assert(isRadioButton).assertIsSelected()
        onNodeWithText("Remove it from this device").assert(isRadioButton).assertIsNotSelected()
        onNodeWithText("Nothing is left: 3 rubrics, 1 class, 25 students. The weighted calculator is emptied too.").assertExists()

        tap("Continue")
        assertEquals(listOf("local removes=false"), service.calls.filter { it.startsWith("local") })
        onNodeWithText("The data stays on this device").assertExists()
    }

    @Test
    fun anAccountDeletedElsewhere_removesOnlyAfterTheScreensHaveClosed() = runComposeUiTest {
        deletedElsewhere(hasOldAppData = true)
        showWindow()
        onNodeWithText("Grade scales and weighted grades of the previous app", substring = true).assertExists()
        tap("Remove it from this device")
        service.calls.clear()

        tap("Continue")

        assertEquals(listOf("screens left", "local removes=true"), service.calls)
    }

    @Test
    fun anAccountDeletedElsewhere_namesTheGradeScales() = runComposeUiTest {
        deletedElsewhere()
        deletion.overview = Some(DeletionFakes.overviewOf(LocalDataOwner.ThisAccount, ownScales = 5))
        showWindow()

        onNodeWithText("Nothing is left: 5 grade scales, 3 rubrics, 1 class, 25 students.", substring = true).assertExists()
    }

    /** The way out if the account does exist. */
    @Test
    fun anAccountDeletedElsewhere_leadsToTheSignIn() = runComposeUiTest {
        deletedElsewhere()
        showWindow()
        tap("Sign in again")

        assertEquals(1, signIns)
        assertEquals(0, dismissals)
    }
}
