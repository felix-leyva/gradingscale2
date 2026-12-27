package de.felixlf.gradingscale2.features.sharing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.features.sharing.FakeSessionAccountService
import de.felixlf.gradingscale2.entities.features.sharing.FakeSharedCatalog
import de.felixlf.gradingscale2.entities.features.sharing.MySharedUIModelImpl
import de.felixlf.gradingscale2.entities.features.sharing.OwnShares
import de.felixlf.gradingscale2.entities.features.sharing.ReportUIModelImpl
import de.felixlf.gradingscale2.entities.features.sharing.SharingCalls
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.theme.AppTheme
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

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class MySharedAndReportWindowTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val catalog = FakeSharedCatalog().apply { shares += listOf(OwnShares.first, OwnShares.second) }
    private val calls = SharingCalls(
        catalog = catalog,
        showSnackbar = ShowTextSnackbarUseCase { _, _ -> },
        scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob()),
    )

    private fun mine() = MySharedViewModel(
        MySharedUIModelImpl(CoroutineScope(Dispatchers.Unconfined + SupervisorJob()), calls, FakeSessionAccountService()),
    )

    private fun report() = ReportViewModel(ReportUIModelImpl(CoroutineScope(Dispatchers.Unconfined + SupervisorJob()), calls))

    @Test
    fun theListSaysWhatEachItemIs_andStopAsksFirst() = runComposeUiTest {
        val viewModel = mine()
        setContent { AppTheme { MySharedItemsWindow(onDismiss = {}, viewModel = viewModel) } }
        waitForIdle()

        onNodeWithText("Rubric · Germany, Berlin · 1 Jan 1970").assertExists()
        onNodeWithText("Grade scale · Germany · 1 Jan 1970").assertExists()
        onNodeWithText("Waiting for review · not in search yet").assertExists()
        onNodeWithText("Questions, or something to remove? Write to").assertExists()
        onNodeWithText("gradingscaleapp@gmail.com").assertExists()
        onNodeWithContentDescription("Stop sharing “Grades 1–6”").performScrollTo().performClick()
        waitForIdle()

        onNodeWithText("Stop sharing “Grades 1–6”?").assertExists()
        onNodeWithText("Your own grade scale stays as it is.", substring = true).assertExists()
        assertEquals(emptyList(), catalog.removed)
        onNodeWithText("Stop sharing").performScrollTo().performClick()
        waitForIdle()

        assertEquals(listOf(OwnShares.second.id), catalog.removed)
        onNodeWithText("“Grades 1–6” is no longer shared.").assertExists()
        onNodeWithText("Grades 1–6").assertDoesNotExist()
        onNodeWithText("Oral exam").assertExists()
    }

    @Test
    fun aTapOutsideTheStopQuestion_answersCancel_onAPhone() = tapOutsideTheQuestion(width = 400, height = 800)

    @Test
    fun aTapOutsideTheStopQuestion_answersCancel_onADesktop() = tapOutsideTheQuestion(width = 1400, height = 900)

    private fun tapOutsideTheQuestion(width: Int, height: Int) = runDesktopComposeUiTest(width, height) {
        val viewModel = mine()
        var closed = 0
        setContent { AppTheme { MySharedItemsWindow(onDismiss = { closed++ }, viewModel = viewModel) } }
        waitForIdle()
        onNodeWithContentDescription("Stop sharing “Grades 1–6”").performScrollTo().performClick()
        waitForIdle()

        onAllNodes(isRoot()).onLast().performTouchInput { click(Offset(5f, 5f)) }
        waitForIdle()

        onNodeWithText("My shared items").assertIsDisplayed()
        onNodeWithText("Stop sharing “Grades 1–6”?").assertDoesNotExist()
        assertEquals(0, closed)
        assertEquals(emptyList(), catalog.removed)
    }

    @Test
    fun closingWhileAStopRuns_saysSo_onAPhone() = closeWhileStopping(width = 400, height = 800)

    @Test
    fun closingWhileAStopRuns_saysSo_onADesktop() = closeWhileStopping(width = 1400, height = 900)

    /** The share window under the list listens, so that the snackbar with the outcome is not behind it. */
    private fun closeWhileStopping(width: Int, height: Int) = runDesktopComposeUiTest(width, height) {
        catalog.gate = CompletableDeferred()
        val viewModel = mine()
        var closed = 0
        var closedWhileStopping = 0
        setContent {
            AppTheme {
                MySharedItemsWindow(
                    onDismiss = { closed++ },
                    onDismissWhileStopping = { closedWhileStopping++ },
                    viewModel = viewModel,
                )
            }
        }
        waitForIdle()
        onNodeWithContentDescription("Stop sharing “Grades 1–6”").performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Stop sharing").performScrollTo().performClick()
        waitForIdle()

        onAllNodes(isRoot()).onLast().performTouchInput { click(Offset(5f, 5f)) }
        waitForIdle()

        assertEquals(1, closedWhileStopping)
        assertEquals(0, closed)
    }

    @Test
    fun aReportNeedsAReason_andClosesTheWindowOnceItArrived() = runComposeUiTest {
        val viewModel = report()
        var closed = 0
        setContent { AppTheme { ReportWindow(OwnShares.first.id, SharedType.Rubrics, { closed++ }, viewModel) } }
        waitForIdle()

        onNodeWithText("Report this rubric").assertExists()
        onNodeWithText("Questions, or something to remove? Write to").assertExists()
        onNodeWithText("gradingscaleapp@gmail.com").assertExists()
        onNodeWithText("Send report").assertIsNotEnabled()
        onNodeWithText("We look at these first.").performScrollTo().performClick()
        onNodeWithText("Send report").performScrollTo().performClick()
        waitForIdle()

        assertEquals(listOf(OwnShares.first.id to ReportReason.Person), catalog.reports)
        assertEquals(1, closed)
    }
}
