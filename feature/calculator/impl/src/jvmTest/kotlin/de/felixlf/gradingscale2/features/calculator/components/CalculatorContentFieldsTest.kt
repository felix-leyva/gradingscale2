package de.felixlf.gradingscale2.features.calculator.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.entities.features.calculator.GradeScaleCalculatorUIState
import de.felixlf.gradingscale2.entities.settings.CalculationSettings
import de.felixlf.gradingscale2.entities.settings.CalculationStrategies
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.entities.util.MockGradeScalesGenerator
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** The three number fields together, with whole numbers and 17 of 30 points at the start. */
@OptIn(ExperimentalTestApi::class)
class CalculatorContentFieldsTest {
    private var state by mutableStateOf(
        GradeScaleCalculatorUIState(
            selectedGradeScale = MockGradeScalesGenerator().gradeScales.first(),
            currentPercentage = EXACT,
            totalPoints = 30.0,
            gradeScalesNamesWithId = persistentListOf(),
            rounding = CalculationStrategies.resultRounding(CalculationSettings(decimals = ShownDecimals.Whole)),
        ),
    )

    @Test
    fun `walking through the fields changes nothing`() = runComposeUiTest {
        showContent()

        listOf(PERCENTAGE, POINTS, PERCENTAGE, TOTAL).forEach { label ->
            field(label).requestFocus()
            letPass()
        }

        assertEquals(EXACT, state.currentPercentage)
        field(PERCENTAGE).assertTextContains("57")
        field(POINTS).assertTextContains("17")
    }

    @Test
    fun `a typed percentage is kept exactly and shown rounded once it is left`() = runComposeUiTest {
        showContent()
        field(PERCENTAGE).requestFocus()
        field(PERCENTAGE).performTextReplacement("80.67")
        letPass()
        field(PERCENTAGE).assertTextContains("80.67")

        field(TOTAL).requestFocus()
        letPass()

        field(PERCENTAGE).assertTextContains("81")
        field(POINTS).assertTextContains("24")
        assertEquals(80.67 / 100.0, state.currentPercentage)
    }

    @Test
    fun `typed points are kept exactly and shown rounded once they are left`() = runComposeUiTest {
        showContent()
        field(POINTS).requestFocus()
        field(POINTS).performTextReplacement("15.6")
        letPass()
        field(POINTS).assertTextContains("15.6")

        field(TOTAL).requestFocus()
        letPass()

        field(POINTS).assertTextContains("16")
        field(PERCENTAGE).assertTextContains("52")
        assertEquals(15.6 / 30.0, state.currentPercentage)
    }

    @Test
    fun `a cleared or impossible number is replaced and the exact one stays`() = runComposeUiTest {
        showContent()
        listOf(PERCENTAGE to "57", POINTS to "17").forEach { (label, shown) ->
            field(label).requestFocus()
            field(label).performTextClearance()
            letPass()
            field(TOTAL).requestFocus()
            letPass()
            field(label).assertTextContains(shown)

            field(label).requestFocus()
            field(label).performTextReplacement("150")
            letPass()
            field(label).assertTextContains("150")
            field(TOTAL).requestFocus()
            letPass()
            field(label).assertTextContains(shown)
        }

        assertEquals(EXACT, state.currentPercentage)
    }

    private fun ComposeUiTest.showContent() = setContent {
        AppTheme {
            CalculatorContent(
                uiState = state,
                onSetTotalPoints = { state = state.copy(totalPoints = it) },
                onSetPoints = { state = state.copy(currentPercentage = it / state.totalPointsVal) },
                onSetPercentage = { state = state.copy(currentPercentage = it) },
                onSelectGradeName = {},
            )
        }
    }

    /** Past the pause after typing. */
    private fun ComposeUiTest.letPass() {
        mainClock.advanceTimeBy(600)
        waitForIdle()
    }

    private fun ComposeUiTest.field(label: String) = onNode(hasSetTextAction() and hasText(label))

    private companion object {
        const val EXACT = 17.0 / 30.0
        const val PERCENTAGE = "Percentage"
        const val POINTS = "Points"
        const val TOTAL = "Total points"
    }
}
