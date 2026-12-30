package de.felixlf.gradingscale2.features.weightedgradecalculator

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedPhoneTop
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.WeightedWideTop
import de.felixlf.gradingscale2.features.weightedgradecalculator.components.weightedCalculatorPreviewState
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** The gear beside the "?", in both layouts: a half-folded tablet has the wide one, but no navigation rail (#396). */
@OptIn(ExperimentalTestApi::class)
class WeightedCalculatorSettingsButtonTest {
    private val phoneTop: @Composable ((() -> Unit)?) -> Unit = {
        WeightedPhoneTop(weightedCalculatorPreviewState(), onSelectGradeScale = {}, onAddGrade = {}, onOpenSettings = it)
    }
    private val wideTop: @Composable ((() -> Unit)?) -> Unit = {
        WeightedWideTop(weightedCalculatorPreviewState(), onAddGrade = {}, onOpenSettings = it)
    }

    @Test
    fun theGearOpensTheSettings() = listOf(phoneTop, wideTop).forEach { top ->
        var opened = 0
        runComposeUiTest {
            setContent { AppTheme { top { opened++ } } }
            onNodeWithContentDescription(HELP).assertExists()
            onNodeWithContentDescription(SETTINGS).performClick()
        }
        assertEquals(1, opened)
    }

    @Test
    fun withARailThereIsNoGear() = listOf(phoneTop, wideTop).forEach { top ->
        runComposeUiTest {
            setContent { AppTheme { top(null) } }
            onNodeWithContentDescription(HELP).assertExists()
            onNodeWithContentDescription(SETTINGS).assertDoesNotExist()
        }
    }

    private companion object {
        const val HELP = "Help"
        const val SETTINGS = "Settings"
    }
}
