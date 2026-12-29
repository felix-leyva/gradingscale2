package de.felixlf.gradingscale2.features.gradeexport

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.gradeexport.ExportTestRun
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.evaluation
import de.felixlf.gradingscale2.entities.features.gradeexport.GradesFixtures.student
import de.felixlf.gradingscale2.entities.models.rubric.Evaluation
import de.felixlf.gradingscale2.entities.models.rubric.SchoolClass
import de.felixlf.gradingscale2.entities.usecases.classes.ClassDetails
import de.felixlf.gradingscale2.entities.usecases.classes.ClassEvaluation
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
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
class GradeExportWindowsTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val run = ExportTestRun().apply {
        stored = listOf(evaluation("e1", student("Ana"), name = "Oral"), evaluation("e2", student("Ana"), name = "Test")).right()
        classDetails.tryEmit(
            ClassDetails(
                schoolClass = SchoolClass(id = "c", name = "9b"),
                members = persistentListOf(),
                evaluations = listOf("e1" to "Oral", "e2" to "Test").map { (id, name) ->
                    ClassEvaluation(
                        Evaluation(id = id, rubricId = "r", name = name, classId = "c", className = "9b"),
                        "Rubric",
                        completedCount = 1,
                    )
                }.toImmutableList(),
            ),
        )
    }
    private var dismissals = 0

    private fun scope() = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())

    private fun ComposeUiTest.show(widthDp: Int, window: @Composable () -> Unit) {
        setContent {
            val windowInfo = object : WindowInfo by LocalWindowInfo.current {
                override val containerSize = IntSize(widthDp, 900)
            }
            CompositionLocalProvider(LocalWindowInfo provides windowInfo) { AppTheme(content = window) }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.showEvaluation(widthDp: Int) {
        val viewModel = EvaluationExportViewModel(run.evaluationUIModel(scope()))
        show(widthDp) { EvaluationExportWindow(evaluationId = "e1", onDismiss = { dismissals++ }, viewModel = viewModel) }
    }

    private fun ComposeUiTest.showClass(widthDp: Int) {
        val viewModel = ClassExportViewModel(run.classUIModel(scope()))
        show(widthDp) { ClassExportWindow(classId = "c", onDismiss = { dismissals++ }, viewModel = viewModel) }
    }

    private fun ComposeUiTest.tap(text: String) {
        onNodeWithText(text).performClick()
        waitForIdle()
    }

    @Test
    fun theEvaluation_isShownAsItWillBeSaved_andSavedOnce() = listOf(PHONE, DESKTOP).forEach { width ->
        dismissals = 0
        run.savedFiles.clear()
        runComposeUiTest {
            showEvaluation(width)
            onNodeWithText("Oral · 9b · this evaluation only").assertExists()
            onNodeWithText("Ana").assertExists()
            onNodeWithText("All").assertExists()

            tap("Criteria")
            onNodeWithText("All").assertDoesNotExist()
            tap(SAVE)

            assertEquals("Oral 9b.csv", run.savedFiles.single().name)
            assertEquals(1, dismissals)
        }
    }

    @Test
    fun onlyTheDialog_hasACancelButton_asASheetIsSwipedAway() {
        runComposeUiTest {
            showEvaluation(PHONE)
            onNodeWithText("Cancel").assertDoesNotExist()
        }
        runComposeUiTest {
            showEvaluation(DESKTOP)
            tap("Cancel")
            assertEquals(1, dismissals)
        }
    }

    @Test
    fun aFailure_isToldInTheWindow_andTheButtonsStay() = runComposeUiTest {
        run.saveResult = ExportSaveResult.Stopped(ExportSaveStop.NoSpace, isOlderFileIncomplete = true)
        showEvaluation(DESKTOP)

        tap(SAVE)

        onNodeWithText("Not enough free space.", substring = true).assertExists()
        onNodeWithText("it may now be incomplete", substring = true).assertExists()
        onNodeWithText(SAVE).assertIsEnabled()
        assertEquals(0, dismissals)
    }

    @Test
    fun anEvaluationWhichCannotBeRead_offersToTryAgain() = runComposeUiTest {
        val stored = run.stored
        run.stored = emptyList<Nothing>().right()
        showEvaluation(PHONE)
        onNodeWithText(SAVE).assertIsNotEnabled()
        onNodeWithText(COPY).assertIsNotEnabled()

        run.stored = stored
        tap("Try again")

        onNodeWithText(SAVE).assertIsEnabled()
        onNodeWithText("Your data could not be read.").assertDoesNotExist()
    }

    @Test
    fun theClass_isChosenFirstAndSavedThen() = listOf(PHONE, DESKTOP).forEach { width ->
        dismissals = 0
        run.savedFiles.clear()
        runComposeUiTest {
            showClass(width)
            onNodeWithText("2 of 2 selected").assertExists()
            onNodeWithText("Oral").assertIsOn().assertHeightIsAtLeast(48.dp)

            tap("Oral")
            onNodeWithText("Oral").assertIsOff()
            tap("Continue")
            onNodeWithText("9b · 1 of 2 evaluations").assertExists()
            tap("Back")
            onNodeWithText("Oral").assertIsOff()
            tap("Continue")
            tap(SAVE)

            assertEquals("9b grades.csv", run.savedFiles.single().name)
            assertEquals(1, dismissals)
        }
    }

    @Test
    fun withoutATick_continueIsDisabled() = runComposeUiTest {
        showClass(PHONE)

        tap("Deselect all")
        onNodeWithText("0 of 2 selected").assertExists()
        onNodeWithText("Continue").assertIsNotEnabled()

        tap("Select all")
        onNodeWithText("Continue").assertIsEnabled()
    }

    private companion object {
        const val PHONE = 400
        const val DESKTOP = 1000
        const val SAVE = "Save file for Excel (CSV)"
        const val COPY = "Copy for Word / Docs"
    }
}
