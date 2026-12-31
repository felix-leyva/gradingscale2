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
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.settings.SettingsCommand
import de.felixlf.gradingscale2.entities.settings.ShownDecimals
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.utils.LocalDecimalSeparator
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class RoundingSectionTest {
    private val commands = mutableListOf<SettingsCommand>()
    private val labels = mapOf(
        ShownDecimals.Whole to "Whole",
        ShownDecimals.One to "1 decimal",
        ShownDecimals.Two to "2 decimals",
    )
    private val radioButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)

    private fun runSection(
        decimals: ShownDecimals? = ShownDecimals.Two,
        separator: Char = '.',
        fontScale: Float = 1f,
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = 390, height = 900) {
        setContent {
            CompositionLocalProvider(LocalDecimalSeparator provides separator, LocalDensity provides Density(1f, fontScale)) {
                AppTheme {
                    Box(Modifier.width(342.dp)) {
                        RoundingSection(settingsPreviewState(decimals = decimals), onCommand = { commands += it })
                    }
                }
            }
        }
        block()
    }

    /** With large text too, where rows replace the segments. */
    @Test
    fun threeRadioButtonsStandInANamedGroup_andOneIsSelected() = choices().forEach { (chosen, fontScale) ->
        runSection(chosen, fontScale = fontScale) {
            onNodeWithText("Rounding").assert(isHeading())
            onAllNodes(isSelectable() and radioButton and hasAnyAncestor(hasContentDescription("Rounding"))).assertCountEquals(3)
            onAllNodes(isSelected()).assertCountEquals(1)
            onNodeWithText(labels.getValue(chosen)).assertIsSelected()
        }
    }

    @Test
    fun beforeTheSettingIsRead_noneIsSelected() = runSection(decimals = null) {
        onAllNodes(isSelectable()).assertCountEquals(3)
        onAllNodes(isSelected()).assertCountEquals(0)
    }

    private fun choices() = listOf(1f, 2f).flatMap { fontScale -> ShownDecimals.entries.map { it to fontScale } }

    @Test
    fun aTapChoosesTheOptionWithThatName() = listOf(1f, 2f).forEach { fontScale ->
        commands.clear()
        runSection(fontScale = fontScale) {
            val tapped = listOf(ShownDecimals.One, ShownDecimals.Two, ShownDecimals.Whole)
            tapped.forEach { onNodeWithText(labels.getValue(it)).performClick() }

            assertEquals(tapped.map { SettingsCommand.ChooseDecimals(it) }, commands.toList())
        }
    }

    @Test
    fun theOptionsStandSideBySide_andBelowEachOtherWithLargeText() = listOf(1f to 1, 2f to 3).forEach { (fontScale, lines) ->
        runSection(fontScale = fontScale) {
            val tops = labels.values.map { onNodeWithText(it).getUnclippedBoundsInRoot().top }
            assertEquals(lines, tops.distinct().size, "$fontScale")
        }
    }

    @Test
    fun theExampleFollowsTheOption_andTheNoteDoesNot() {
        mapOf(ShownDecimals.Whole to "57", ShownDecimals.One to "56.7", ShownDecimals.Two to "56.67").forEach { (option, percent) ->
            runSection(option) {
                onNodeWithText(
                    "17 of 30 points reads $percent\u00A0%. The grade always comes from the exact value: " +
                        "if the next grade starts at 81\u00A0%, 80.6\u00A0% never reads as 81\u00A0%.",
                ).assertExists()
            }
        }
    }

    @Test
    fun numbersUseTheSignOfTheDevice() = runSection(separator = ',') {
        onNodeWithText("56,67\u00A0%", substring = true).assertExists()
        onNodeWithText("80,6\u00A0%", substring = true).assertExists()
        onNodeWithText("56.67", substring = true).assertDoesNotExist()
    }
}
