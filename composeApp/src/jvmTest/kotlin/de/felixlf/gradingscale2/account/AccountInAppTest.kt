package de.felixlf.gradingscale2.account

import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import arrow.core.Either
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.Account
import de.felixlf.gradingscale2.entities.models.account.AccountDeletionStage
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.AccountIdToken
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.entities.models.account.PendingAccountDeletion
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetupState
import de.felixlf.gradingscale2.feature.account.di.accountFeatureModule
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.settings.di.settingsFeatureModule
import de.felixlf.gradingscale2.navigation.AppNavState
import de.felixlf.gradingscale2.navigation.Destinations
import de.felixlf.gradingscale2.navigation.EvaluationTestWorld
import de.felixlf.gradingscale2.navigation.NavTestApp
import de.felixlf.gradingscale2.navigation.RubricPart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The real account screens in the whole app; only the server is missing. */
@OptIn(ExperimentalTestApi::class)
class AccountInAppTest {
    private val teacher = Account("uid", "ana@example.com", AccountProvider.Password, isEmailConfirmed = true)

    private inner class SignedInService : AccountService {
        override val session = MutableStateFlow<AccountSession>(AccountSession.SignedIn(teacher, survivesRestart = true))

        override suspend fun signOut(): Either<AccountError, Unit> = Unit.right().onRight { session.value = AccountSession.SignedOut }

        override suspend fun createAccount(email: String, password: String): Either<AccountError, Account> = error("not used")
        override suspend fun signIn(email: String, password: String): Either<AccountError, Account> = error("not used")
        override suspend fun sendConfirmationEmail(): Either<AccountError, Unit> = error("not used")
        override suspend fun reload(): Either<AccountError, Account> = error("not used")
        override suspend fun sendPasswordReset(email: String): Either<AccountError, Unit> = error("not used")
        override suspend fun idToken(forceRefresh: Boolean): Either<AccountError, AccountIdToken> = error("not used")
    }

    private val service = SignedInService()
    private val deletion = DeletionInAppFakes(service)
    private val world = EvaluationTestWorld("Ana")
    private val firstSync = FirstSyncInAppFake()
    private val noSyncNotices = module { single<SyncNotices> { InAppSyncNotices() } }
    private val app = NavTestApp(
        world.modules + settingsFeatureModule + accountFeatureModule + AccountProbes().switchedOn +
            deletion.module + firstSync.module + module { single<AccountService> { service } } + noSyncNotices +
            module { single<AccountDevices> { InAppAccountDevices() } },
    )

    /** The window of the first sync is nobody's to open: it comes by itself, over wherever the teacher is. */
    @Test
    fun theFirstSyncAsksOverTheApp_andCancelSignsOut() = app.run {
        firstSync.state.value = SyncSetupState.Asks(firstSync.question)
        waitForIdle()

        onNodeWithText("Cancel and stay signed out").performScrollTo().performClick()
        waitForIdle()

        assertEquals(AccountSession.SignedOut, service.session.value)
    }

    /** The cards of the first sync are on a list of the tab where the teacher was (#363). */
    @Test
    fun answeringTheFirstSync_closesTheScreens_andStaysOnTheTab() = app.run {
        with(app) {
            navigate {
                selectTab(Destinations.RubricsAndClasses)
                open(EditRubricRoute(EvaluationTestWorld.RUBRIC_ID))
                selectPart(RubricPart.Evaluations)
            }
        }
        firstSync.state.value = SyncSetupState.Asks(firstSync.question)
        waitForIdle()

        onNodeWithText("Continue").performScrollTo().performClick()
        waitForIdle()
        mainClock.advanceTimeBy(1_000)
        waitForIdle()

        assertEquals(1, firstSync.combined)
        assertEquals(AppNavState.Start.copy(tab = Destinations.RubricsAndClasses), app.controller.state)
    }

    private fun ComposeUiTest.tap(text: String) {
        onNodeWithText(text).performScrollTo().performClick()
        waitForIdle()
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
    }

    private fun ComposeUiTest.openAccountOnTheRubrics() {
        with(app) { navigate { selectTab(Destinations.RubricsAndClasses) } }
        openAccount()
    }

    @Test
    fun acceptingTheTermsForStudentsData_closesTheScreensAndTheWindow() = app.run {
        with(app) {
            navigate {
                selectTab(Destinations.RubricsAndClasses)
                open(EditRubricRoute(EvaluationTestWorld.RUBRIC_ID))
                selectPart(RubricPart.Evaluations)
            }
        }
        firstSync.state.value = SyncSetupState.Asks(firstSync.terms)
        waitForIdle()

        tap("Accept and synchronise")

        assertEquals(listOf(firstSync.terms), firstSync.accepted)
        assertEquals(AppNavState.Start.copy(tab = Destinations.RubricsAndClasses), app.controller.state)
        onNode(isDialog()).assertDoesNotExist()
    }

    /** Who does not accept stays signed in without sync, and finds the terms again in the account panel (#476). */
    @Test
    fun notNow_keepsTheTeacherSignedIn_andThePanelLeadsBackToTheTerms() = app.run {
        firstSync.state.value = SyncSetupState.Asks(firstSync.terms)
        waitForIdle()

        tap("Not now")

        onNode(isDialog()).assertDoesNotExist()
        assertEquals(AccountSession.SignedIn(teacher, survivesRestart = true), service.session.value)
        assertEquals(emptyList(), firstSync.accepted)

        openAccountOnTheRubrics()
        tap("Read the terms")
        tap("Accept and synchronise")

        assertEquals(listOf(firstSync.terms), firstSync.accepted)
    }

    /** Agreeing to lose the data of another account does not outlive "Not now", so the panel does not offer the terms. */
    @Test
    fun notNowAfterReplace_closingThePanelAsksAboutTheDataAgain() = app.run {
        firstSync.state.value = SyncSetupState.Asks(firstSync.otherData)
        waitForIdle()
        tap("Replace it with my account")
        tap("Continue")
        tap("Not now")
        openAccountOnTheRubrics()
        onNodeWithText("Sync has not started yet").assertExists()
        onNodeWithText("Read the terms").assertDoesNotExist()

        onNode(isDialog()).performMouseInput { click(Offset(2f, 2f)) }
        waitForIdle()
        mainClock.advanceTimeBy(1_000)
        waitForIdle()

        onNodeWithText("This device has data of another account").assertExists()
        assertEquals(emptyList(), firstSync.accepted)
    }

    @Test
    fun signingOut_closesThePanelAndLeavesTheData() = app.run {
        with(app) { navigate { selectTab(Destinations.RubricsAndClasses) } }
        openAccount()
        onNodeWithText("ana@example.com").assertExists()
        onNodeWithText("Sign out of this device").performScrollTo().performClick()
        waitForIdle()

        onNodeWithText("Sign out").performScrollTo().performClick()
        waitForIdle()

        onNode(isDialog()).assertDoesNotExist()
        onNodeWithText(EvaluationTestWorld.EVALUATION_NAME).assertExists()
        openSettings()
        onNodeWithText("Not signed in").assertExists()
    }

    /** The real panel draws nothing and hands on to the sign-in window, which is what closes the settings (#472). */
    @Test
    fun signedOut_theRowOfTheSettingsEndsOnTheSignInWindowAlone() = app.run {
        service.session.value = AccountSession.SignedOut
        with(app) { navigate { selectTab(Destinations.RubricsAndClasses) } }

        openAccount()

        onAllNodes(isDialog()).assertCountEquals(1)
        onNodeWithText("Account and sync").assertDoesNotExist()
        onNodeWithText("Not now").assertExists()
    }

    @Test
    fun anExpiredSignIn_isToldAndLeadsToTheEmailForm() = app.run {
        service.session.value = AccountSession.SignInExpired(teacher)
        with(app) { navigate { selectTab(Destinations.RubricsAndClasses) } }
        onNode(settingsGear and hasStateDescription("Account, sign-in expired")).assertExists()

        onNodeWithText("Sign in again").performClick()
        waitForIdle()

        onNodeWithText("Forgot password?").assertExists()
        onNodeWithText("ana@example.com").assertExists()
    }

    private fun ComposeUiTest.openDeletion() {
        openAccount()
        onNodeWithText("Delete account and online copy…").performScrollTo().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.confirmWithPassword() {
        onNode(hasSetTextAction() and hasContentDescription("Password")).performTextInput("secret123")
        onNodeWithText("Delete account").performScrollTo().performClick()
        waitForIdle()
    }

    /** An open editor saves its rubric once more when it is hidden, and Undo writes too: both would bring data back. */
    @Test
    fun removingTheData_waitsUntilTheEditorAndItsUndoAreGone() = app.run {
        with(app) {
            navigate {
                selectTab(Destinations.RubricsAndClasses)
                open(EditRubricRoute(EvaluationTestWorld.RUBRIC_ID))
                selectPart(RubricPart.Evaluations)
            }
        }
        CoroutineScope(Dispatchers.Main).launch {
            world.snackbarHostState.showSnackbar("deleted", actionLabel = "Undo", duration = SnackbarDuration.Indefinite)
        }
        waitForIdle()
        var place: AppNavState? = null
        var message: SnackbarData? = null
        deletion.onFinishLocal = {
            place = app.controller.state
            message = world.snackbarHostState.currentSnackbarData
        }
        openDeletion()
        onNodeWithText("Remove it from this device too").performClick()
        confirmWithPassword()
        mainClock.advanceTimeBy(1_000)
        waitForIdle()

        assertEquals(listOf(true), deletion.finished)
        assertEquals(AppNavState.Start, place)
        assertNull(message)
        onNodeWithText("Your account was deleted").assertExists()
        assertEquals(emptyList(), world.savedRubrics)
    }

    @Test
    fun keepingTheData_leavesTheTeacherWhereTheyAre() = app.run {
        with(app) { navigate { selectTab(Destinations.RubricsAndClasses) } }
        openDeletion()
        confirmWithPassword()

        assertEquals(listOf(false), deletion.finished)
        onNodeWithText("Close").performClick()
        waitForIdle()
        onNode(isDialog()).assertDoesNotExist()
        onNodeWithText(EvaluationTestWorld.EVALUATION_NAME).assertExists()
    }

    /** After a kill, signed out: only the notice can tell. */
    @Test
    fun dataOfADeletedAccount_isToldWhileSignedOut_andCanBeRemoved() = app.run {
        service.session.value = AccountSession.SignedOut
        deletion.record.value = PendingAccountDeletion("uid", removesLocalData = true, stage = AccountDeletionStage.Local)
        with(app) { navigate { selectTab(Destinations.RubricsAndClasses) } }
        onNodeWithText("The data of a deleted account is still on this device").assertExists()

        onNodeWithText("Choose").performClick()
        waitForIdle()
        onNodeWithText("Your account was deleted. On this device there are still 1 rubric, 1 class, also those added since.").assertExists()
        assertEquals(emptyList(), deletion.finished)
        onNodeWithText("Remove from this device").performClick()
        waitForIdle()
        mainClock.advanceTimeBy(1_000)
        waitForIdle()

        assertEquals(listOf(true), deletion.finished)
        onNodeWithText("The data was removed from this device").assertExists()
    }
}
