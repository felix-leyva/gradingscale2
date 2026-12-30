package de.felixlf.gradingscale2.features.calculator.components

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** The "?" depends on the chosen scale alone, the gear on the callback alone (#396). */
@OptIn(ExperimentalTestApi::class)
class CalculatorHeaderTest {
    private data class Case(val isListPaneVisible: Boolean, val hasScale: Boolean, val hasCallback: Boolean)

    private val both = listOf(false, true)
    private val cases = both.flatMap { pane -> both.flatMap { scale -> both.map { Case(pane, scale, it) } } }

    @Test
    fun theHelpNeedsAScale_andTheGearACallback() = cases.forEach { case ->
        var opened = 0
        runComposeUiTest {
            setContent {
                AppTheme {
                    CalculatorHeader(
                        isListPaneVisible = case.isListPaneVisible,
                        items = persistentListOf(GradeScaleNameAndId(name = "Letter grades", id = "1")),
                        selectedItemId = "1".takeIf { case.hasScale },
                        hasSelectedGradeScale = case.hasScale,
                        onSelectionChange = {},
                        onOpenSettings = { opened += 1 }.takeIf { case.hasCallback },
                    )
                }
            }

            assertEquals(case.hasScale, isShown(hasContentDescription(HELP)), "help, $case")
            assertEquals(case.hasCallback, isShown(hasContentDescription(SETTINGS)), "gear, $case")
            assertEquals(!case.isListPaneVisible, isShown(hasText(DROPDOWN)), "dropdown, $case")
            if (case.hasCallback) onNodeWithContentDescription(SETTINGS).performClick()
        }
        assertEquals(if (case.hasCallback) 1 else 0, opened, "$case")
    }

    private fun ComposeUiTest.isShown(matcher: SemanticsMatcher) = onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private companion object {
        const val HELP = "Help"
        const val SETTINGS = "Settings"
        const val DROPDOWN = "Select a grade scale"
    }
}
