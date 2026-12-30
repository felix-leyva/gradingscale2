package de.felixlf.gradingscale2.features.sharing

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.features.sharing.FakeSharedCatalog
import de.felixlf.gradingscale2.entities.features.sharing.ReportUIModelImpl
import de.felixlf.gradingscale2.entities.features.sharing.SharingCalls
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.feature.sharing.api.ModerationTarget
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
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

/** The menu, the report of a person and the question before a block (#298), as a sheet and as a dialog. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ModerationWindowsTest {
    private val catalog = FakeSharedCatalog()
    private val events = mutableListOf<String>()
    private val rubric = ModerationPreviewData.rubric
    private val unnamedScale = ModerationPreviewData.unnamedScale

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun onPhoneAndDesktop(test: ComposeUiTest.() -> Unit) = listOf(400 to 900, 1_200 to 900).forEach { (width, height) ->
        events.clear()
        catalog.personReports.clear()
        runDesktopComposeUiTest(width = width, height = height, block = test)
    }

    private fun ComposeUiTest.showMenu(target: ModerationTarget) = setContent {
        AppTheme {
            ModerationMenu(
                target = target,
                expanded = true,
                onDismiss = { events += "closed" },
                onReportItem = { events += "report item" },
                onHide = { events += "hide" },
                onReportPerson = { events += "report person" },
                onBlock = { events += "block" },
            )
        }
    }

    private fun ComposeUiTest.showReport(target: ModerationTarget) {
        val scope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        val calls = SharingCalls(catalog, ShowTextSnackbarUseCase { _, _ -> events += "snackbar" }, scope)
        val viewModel = ReportViewModel(ReportUIModelImpl(scope, calls))
        setContent { AppTheme { PersonReportWindow(target, onDismiss = { events += "closed" }, viewModel = viewModel) } }
        waitForIdle()
    }

    @Test
    fun theMenuClosesBeforeItTellsTheChoice() = onPhoneAndDesktop {
        showMenu(rubric)
        waitForIdle()

        onNodeWithText("Report this rubric").performClick()
        onNodeWithText("Hide this rubric").performClick()
        onNodeWithText("R. Klein").performClick()
        onNodeWithText("Hides what they share").performClick()

        assertEquals(
            listOf("closed", "report item", "closed", "hide", "closed", "report person", "closed", "block"),
            events,
        )
    }

    @Test
    fun aGradeScaleOfSomeoneWithoutAName_isCalledThat() = onPhoneAndDesktop {
        showMenu(unnamedScale)
        waitForIdle()

        onNodeWithText("Report this grade scale").assertExists()
        onNodeWithText("Hide this grade scale").assertExists()
        onNodeWithText("No name given").assertExists()
    }

    @Test
    fun aPersonIsReportedForAReason_andTheWindowClosesOnceItArrived() = onPhoneAndDesktop {
        showReport(rubric)

        onNodeWithText("Report this person").assertExists()
        onNodeWithText("R. Klein, who shared “Oral exam, year 9”").assertExists()
        onNodeWithText("Shares offensive things or spam").assertExists()
        onNodeWithText("Something else").assertExists()
        onNodeWithText("gradingscaleapp@gmail.com").assertExists()
        onNodeWithText("Send report").assertIsNotEnabled()
        onNodeWithText("Shares names of students or other people").performScrollTo().performClick()
        onNodeWithText("Send report").performScrollTo().performClick()
        waitForIdle()

        assertEquals(listOf(Triple(rubric.id, rubric.by, ReportReason.Person)), catalog.personReports)
        assertEquals(setOf("snackbar", "closed"), events.toSet())
    }

    @Test
    fun aReportWhichFails_staysOpen_andSaysWhy() {
        catalog.failure = SharingError.Unreachable
        onPhoneAndDesktop {
            showReport(unnamedScale)
            onNodeWithText("The person who shared “Points scale”").assertExists()
            onNodeWithText("Something else").performScrollTo().performClick()
            onNodeWithText("Send report").performScrollTo().performClick()
            waitForIdle()

            onNodeWithText("Could not reach the server", substring = true).assertExists()
            assertEquals(emptyList(), events)
        }
    }

    @Test
    fun theQuestionBeforeABlock_blocksOnlyOnBlock() = onPhoneAndDesktop {
        setContent {
            AppTheme { BlockQuestionWindow(SharedType.Rubrics, onBlock = { events += "block" }, onDismiss = { events += "closed" }) }
        }
        waitForIdle()

        onNodeWithText("from the same account or installation as this rubric.", substring = true).assertExists()
        onNodeWithText("To have something removed for everyone, report it.").assertExists()
        onNodeWithText("Cancel").performScrollTo().performClick()
        assertEquals(listOf("closed"), events)
        onNodeWithText("Block").performScrollTo().performClick()
        assertEquals(listOf("closed", "block"), events)
    }

    @Test
    fun theRulesStepSaysThatTheAcceptanceWasNotStored() = onPhoneAndDesktop {
        setContent { AppTheme { SharingRulesContent(AdaptiveLayout.Phone, onDismiss = {}, onAccept = {}, hasFailed = true) } }
        waitForIdle()

        onNodeWithText("This could not be saved. Try again.").assertExists()
    }
}
