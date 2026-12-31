package de.felixlf.gradingscale2.features.weightedgradecalculator

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGradeWithName
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedDonutChart
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.gradeCountText
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.gradeColors
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertFalse

@OptIn(ExperimentalTestApi::class)
class WeightedGradeCountTest {
    @Test
    fun `one grade is counted in the singular`() = runComposeUiTest {
        setContent {
            Text(gradeCountText(1))
            Text(gradeCountText(2))
        }

        onNodeWithText("1 grade").assertExists()
        onNodeWithText("2 grades").assertExists()
    }

    /** #7: a grade added without a scale of its own is called "new grade", which was cut in the donut. */
    @Test
    fun `a long grade name is shown whole in the donut`() = runComposeUiTest {
        val grade = WeightedGradeWithName(
            grade = WeightedGrade(percentage = 0.5, weight = 1.0, uuid = "1"),
            name = "new grade",
            percentText = "50",
            pointsText = "0.5",
        )
        setContent {
            AppTheme {
                WeightedDonutChart(
                    weightedGrades = persistentListOf(grade),
                    totalWeight = 1.0,
                    resultingGradeColor = MaterialTheme.gradeColors.forPercentage(0.5),
                    resultingGradeName = "new grade",
                )
            }
        }
        waitForIdle()

        val layouts = mutableListOf<TextLayoutResult>()
        onNodeWithText("new grade").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }

        val layout = layouts.single()
        assertFalse(layout.hasVisualOverflow)
        assertFalse(layout.isLineEllipsized(layout.lineCount - 1))
    }
}
