package de.felixlf.gradingscale2.features.dataexport

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.dataexport.ExportTestRun
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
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
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ExportWindowTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val run = ExportTestRun()
    private var dismissals = 0

    private fun ComposeUiTest.showWindow(widthDp: Int = 1000) {
        val viewModel = ExportViewModel(run.uiModel(CoroutineScope(Dispatchers.Unconfined + SupervisorJob())))
        setContent {
            val windowInfo = object : WindowInfo by LocalWindowInfo.current {
                override val containerSize = IntSize(widthDp, 900)
            }
            CompositionLocalProvider(LocalWindowInfo provides windowInfo) {
                AppTheme { ExportWindow(onDismiss = { dismissals++ }, viewModel = viewModel) }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.tap(text: String) {
        onNodeWithText(text).performClick()
        waitForIdle()
    }

    private val warning = "Contains student names and grades"

    @Test
    fun theWarningAboutPupils_staysWhateverIsChosen() = runComposeUiTest {
        showWindow()
        onNodeWithText(warning).assertIsDisplayed()

        tap(EVERYTHING)
        onNodeWithText(warning).assertIsDisplayed()

        tap(GRADES)
        onNodeWithText(warning).assertIsDisplayed()
    }

    @Test
    fun theRowsAreCheckboxes_andExportNeedsOne() = runComposeUiTest {
        showWindow()
        onNodeWithText(EVERYTHING).assertIsOn().assertHeightIsAtLeast(48.dp)
        onNodeWithText("Export").assertIsEnabled()

        tap(EVERYTHING)
        tap(GRADES)

        onNodeWithText(EVERYTHING).assertIsOff()
        onNodeWithText("Export").assertIsNotEnabled()
    }

    @Test
    fun theCounts_areThoseOfTheData() = runComposeUiTest {
        showWindow()

        onNodeWithText("3 rubrics, 2 classes, 25 students, 6 evaluations and your grade scales", substring = true).assertExists()
    }

    @Test
    fun whileItRuns_theWindowSaysSo_andCanBeClosed() = runComposeUiTest {
        run.saver.gate = CompletableDeferred()
        showWindow()

        tap("Export")

        onNodeWithContentDescription("Exporting", useUnmergedTree = true).assertExists()
        onNodeWithText(EVERYTHING).assertIsNotEnabled()
        tap("Cancel")
        assertEquals(1, dismissals)
    }

    @Test
    fun theSavedFiles_areNamed_withTheWarningAgain() = runComposeUiTest {
        showWindow()

        tap("Export")

        onNodeWithText("Your files are saved").assertExists()
        onNodeWithText(ExportTestRun.JSON).assertExists()
        onNodeWithText(ExportTestRun.CSV).assertExists()
        onNodeWithText("They contain student names", substring = true).assertExists()
        onNodeWithText("Show in folder").assertDoesNotExist()
        tap("Done")
        assertEquals(1, dismissals)
    }

    @Test
    fun onlyAFolder_canBeShown() = runComposeUiTest {
        run.saver.place = SavedPlace.Folder("/exports/everything.json")
        showWindow()
        tap("Export")

        tap("Show in folder")

        assertEquals(1, run.saver.shownFolders.size)
        assertEquals(0, dismissals)
    }

    @Test
    fun aBrowserAndAShareSheet_claimNothingWasSaved() = listOf(
        SavedPlace.Downloads to "Your files are downloading",
        SavedPlace.Shared to "Your files were handed over",
    ).forEach { (place, title) ->
        runComposeUiTest {
            run.saver.place = place
            showWindow()

            tap("Export")

            onNodeWithText(title).assertExists()
            onNodeWithText("saved", substring = true).assertDoesNotExist()
            onNodeWithText("You chose", substring = true).assertDoesNotExist()
            onNodeWithText("no copy", substring = true).assertDoesNotExist()
        }
    }

    @Test
    fun aFailure_namesTheReasonAndTheFiles_andTriesAgain() = runComposeUiTest {
        run.saver.stop = ExportSaveStop.NoPermission
        run.saver.savesBeforeStop = 1
        run.saver.isOlderFileIncomplete = true
        showWindow()

        tap("Export")

        onNodeWithText("No permission to save there").assertExists()
        onNodeWithText("“$GRADES” was not saved.").assertExists()
        onNodeWithText("Saved before the error: ${ExportTestRun.JSON}").assertExists()
        onNodeWithText("If you replaced an older file, it may now be incomplete.").assertExists()
        run.saver.stop = null
        tap("Try again")
        onNodeWithText("Your files are saved").assertExists()
    }

    @Test
    fun aFailureInABrowserOrAfterAShareSheet_claimsNothingWasSaved() = listOf(
        SavedPlace.Downloads to "Download started before the error: ${ExportTestRun.JSON}",
        SavedPlace.Shared to "Handed over before the error: ${ExportTestRun.JSON}",
    ).forEach { (place, line) ->
        runComposeUiTest {
            run.saver.place = place
            run.saver.stop = ExportSaveStop.Failed
            run.saver.savesBeforeStop = 1
            showWindow()

            tap("Export")

            onNodeWithText(line).assertExists()
            onNodeWithText("Saved before", substring = true).assertDoesNotExist()
        }
    }

    @Test
    fun theButtons_standSideBySideInADialog_andOnTopOfEachOtherInASheet() {
        runComposeUiTest {
            showWindow(widthDp = 1000)
            val export = onNodeWithText("Export").getUnclippedBoundsInRoot()
            val cancel = onNodeWithText("Cancel").getUnclippedBoundsInRoot()
            assertTrue(cancel.right <= export.left, "$cancel, $export")
        }
        runComposeUiTest {
            showWindow(widthDp = 400)
            val export = onNodeWithText("Export").getUnclippedBoundsInRoot()
            val cancel = onNodeWithText("Cancel").getUnclippedBoundsInRoot()
            assertTrue(export.bottom <= cancel.top, "$cancel, $export")
        }
    }

    private companion object {
        const val EVERYTHING = "Everything · .json"
        const val GRADES = "Grades for Excel or LibreOffice · .csv"
    }
}
