package de.felixlf.gradingscale2.features.account

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.common.testAccount
import de.felixlf.gradingscale2.entities.features.account.signin.SignInStep
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIModelImpl
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIState
import de.felixlf.gradingscale2.entities.models.account.AccountSession
import de.felixlf.gradingscale2.features.account.signin.ProvidersStep
import de.felixlf.gradingscale2.features.account.signin.SignInViewModel
import de.felixlf.gradingscale2.features.account.signin.SignInWindow
import de.felixlf.gradingscale2.features.account.signin.SignedInStep
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.export.LocalExportDataAction
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The ways from the account window to "Export my data" (#134). */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ExportEntryTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private var opened = 0
    private val steps = listOf(SignInStep.Providers, SignInStep.SignedIn)

    private fun ComposeUiTest.show(step: SignInStep, isBusy: Boolean = false, action: (() -> Unit)? = { opened++ }) {
        val uiState = SignInUIState(step = step, canUseGoogle = true, isBusy = isBusy)
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalExportDataAction provides action) {
                    if (step == SignInStep.Providers) ProvidersStep(uiState) else SignedInStep(uiState)
                }
            }
        }
    }

    @Test
    fun signedInOrNot_theExportOpensWithATap() = steps.forEach { step ->
        runComposeUiTest {
            opened = 0
            show(step)

            onNodeWithText(EXPORT).assertIsEnabled().assertHeightIsAtLeast(40.dp).performClick()

            assertEquals(1, opened, "$step")
        }
    }

    @Test
    fun whereTheAppOffersNoExport_nothingShows() = steps.forEach { step ->
        runComposeUiTest {
            show(step, action = null)

            onNodeWithText(EXPORT).assertDoesNotExist()
        }
    }

    @Test
    fun whileBusy_theExportIsDisabled() = steps.forEach { step ->
        runComposeUiTest {
            show(step, isBusy = true)

            onNodeWithText(EXPORT).assertIsNotEnabled()
        }
    }

    /** The export closes this window at once, which would end the call. */
    @Test
    fun duringARunningCall_theExportCannotBeOpened() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        val accountService = FakeAccountService(AccountSession.SignedIn(testAccount(), survivesRestart = true)).also { it.gate = gate }
        val viewModel = SignInViewModel(SignInUIModelImpl(CoroutineScope(Dispatchers.Unconfined + SupervisorJob()), accountService))
        setContent {
            AppTheme {
                CompositionLocalProvider(LocalExportDataAction provides { opened++ }) {
                    SignInWindow(onDismiss = {}, viewModel = viewModel)
                }
            }
        }
        waitForIdle()
        onNodeWithText(EXPORT).assertIsEnabled()

        onNodeWithText("Sign out").performClick()
        waitForIdle()

        onNodeWithText(EXPORT).assertIsNotEnabled().performClick()
        assertEquals(0, opened)
        gate.complete(Unit)
    }

    private companion object {
        const val EXPORT = "Export my data"
    }
}
