package de.felixlf.gradingscale2.features.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.settings.SettingsCommand
import de.felixlf.gradingscale2.entities.settings.ChosenGradePercentage
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.utils.LocalDecimalSeparator
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ChosenGradeSectionTest {
    private val commands = mutableListOf<SettingsCommand>()
    private val labels = mapOf(
        ChosenGradePercentage.Lowest to "Lowest percentage",
        ChosenGradePercentage.Middle to "Middle",
        ChosenGradePercentage.Highest to "Highest percentage",
    )
    private val radioButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
    private val group = SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)

    private fun runSection(
        chosenGrade: ChosenGradePercentage? = ChosenGradePercentage.Lowest,
        separator: Char = '.',
        fontScale: Float = 1f,
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = 390, height = 900) {
        setContent {
            CompositionLocalProvider(LocalDecimalSeparator provides separator, LocalDensity provides Density(1f, fontScale)) {
                AppTheme {
                    Box(Modifier.width(342.dp)) { ChosenGradeSection(settingsPreviewState(chosenGrade), onCommand = { commands += it }) }
                }
            }
        }
        block()
    }

    @Test
    fun threeRadioButtonsStandInOneGroup_andOneIsSelected() = ChosenGradePercentage.entries.forEach { chosen ->
        runSection(chosen) {
            onAllNodes(group).assertCountEquals(1)
            onAllNodes(isSelectable() and radioButton and hasAnyAncestor(group)).assertCountEquals(3)
            onAllNodes(isSelected()).assertCountEquals(1)
            onNodeWithText(labels.getValue(chosen)).assertIsSelected()
        }
    }

    @Test
    fun beforeTheSettingIsRead_noneIsSelected() = runSection(chosenGrade = null) {
        onAllNodes(isSelectable()).assertCountEquals(3)
        onAllNodes(isSelected()).assertCountEquals(0)
    }

    /** One node for the screen reader: name, percentage and state together. */
    @Test
    fun aRowSaysItsNameAndItsPercentage() = runSection {
        listOf("Lowest percentage" to "81", "Middle" to "86", "Highest percentage" to "91.99").forEach { (label, percent) ->
            onNode(isSelectable() and hasText(label) and hasText("$percent\u00A0%")).assertExists()
        }
    }

    @Test
    fun aTapOnTheNameOrOnThePercentageChooses() = runSection {
        listOf("Middle", "91.99\u00A0%", "81\u00A0%").forEach { text ->
            // The unmerged text, so that the tap falls on it and not into the middle of the row.
            onNodeWithText(text, useUnmergedTree = true).performClick()
        }

        assertEquals(
            listOf(ChosenGradePercentage.Middle, ChosenGradePercentage.Highest, ChosenGradePercentage.Lowest)
                .map { SettingsCommand.ChooseGradePercentage(it) },
            commands.toList(),
        )
    }

    @Test
    fun everyRowIsHighEnoughForAFinger() = listOf(1f, 2f).forEach { fontScale ->
        runSection(fontScale = fontScale) {
            labels.values.forEach { onNodeWithText(it).assertHeightIsAtLeast(48.dp) }
        }
    }

    @Test
    fun theSectionHasAHeading_andExplainsTheExample() = runSection {
        onNodeWithText("When I choose a grade").assert(isHeading())
        onNodeWithText("a grade from 81\u00A0%, when the next one starts at 92\u00A0%", substring = true).assertExists()
    }

    @Test
    fun percentagesUseTheSignOfTheDevice() = runSection(separator = ',') {
        onNodeWithText("91,99\u00A0%").assertExists()
        onNodeWithText("91.99", substring = true).assertDoesNotExist()
    }
}
