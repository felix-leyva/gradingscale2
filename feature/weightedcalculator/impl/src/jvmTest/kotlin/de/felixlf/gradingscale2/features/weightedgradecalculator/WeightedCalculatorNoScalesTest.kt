package de.felixlf.gradingscale2.features.weightedgradecalculator

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import de.felixlf.gradingscale2.entities.features.weightedgradecalculator.WeightCalculatorUIState
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class WeightedCalculatorNoScalesTest {
    private val progress = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    @Test
    fun withoutScalesTheScreenSaysWhereToCreateOne() = runComposeUiTest {
        setContent { AppTheme { WeightedGradeCalculatorScreen(uiState = state(isLoading = false), onSendCommand = {}) } }
        waitForIdle()

        onNodeWithText("No grade scales").assertIsDisplayed()
        onNodeWithText("Grades List", substring = true).assertIsDisplayed()
        onNode(progress).assertDoesNotExist()
    }

    /** The clock stands still, because the spinner never comes to rest. */
    @Test
    fun whileLoadingItSpins() = runComposeUiTest {
        mainClock.autoAdvance = false
        setContent { AppTheme { WeightedGradeCalculatorScreen(uiState = state(isLoading = true), onSendCommand = {}) } }
        mainClock.advanceTimeByFrame()

        onNode(progress).assertExists()
        onNodeWithText("No grade scales").assertDoesNotExist()
    }

    private fun state(isLoading: Boolean) = WeightCalculatorUIState(
        gradeScaleNameAndIds = persistentListOf(),
        selectedGradeScale = null,
        grades = persistentListOf(WeightedGrade(percentage = 0.5, weight = 1.0, uuid = "w1")),
        selectedGrade = null,
        isLoading = isLoading,
    )
}
