package de.felixlf.gradingscale2.features.rubric.a11y

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGridCell
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGridHeader
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightCriterionItem
import de.felixlf.gradingscale2.entities.rubric.QuickPercent
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorPreviewData
import de.felixlf.gradingscale2.features.rubric.components.descriptors.DescriptorTableCell
import de.felixlf.gradingscale2.features.rubric.grading.GradingLevelSheetContent
import de.felixlf.gradingscale2.features.rubric.grading.GradingPreviewData
import de.felixlf.gradingscale2.features.rubric.grading.desktop.GradingGridCellButton
import de.felixlf.gradingscale2.features.rubric.grading.desktop.GradingGridHeaderCell
import de.felixlf.gradingscale2.features.rubric.weights.WeightCriterionRow
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** A screen reader reads a cell's label instead of its texts, so the label has to say everything the cell shows. */
@OptIn(ExperimentalTestApi::class)
class CellLabelsTest {
    @Test
    fun `A written descriptor is part of the label`() = runWith({ DescriptorCell("Few slips.", isEditing = false) }) {
        onNodeWithText("Few slips.").assertContentDescriptionEquals("Accents, 2: Few slips.")
    }

    @Test
    fun `A blank descriptor is still announced as empty`() = runWith({ DescriptorCell(" ", isEditing = false) }) {
        onNodeWithText("from the grade scale").assertContentDescriptionEquals("Accents, 2, empty")
    }

    /** The field reads its own text, so the label would say it twice. */
    @Test
    fun `While editing the label only names the cell`() = runWith({ DescriptorCell("Few slips.", isEditing = true) }) {
        onNodeWithText("Few slips.").assertContentDescriptionEquals("Accents, 2")
    }

    @Test
    fun `An exact value is part of the grading label`() = assertGradingLabel(
        gradingCell(isSelected = true, enteredPercentText = "88"),
        expected = "Accents: Some slight errors, entered 88%",
    )

    @Test
    fun `The grade scale as the source is part of the grading label`() = assertGradingLabel(
        gradingCell(text = "2", isFallback = true),
        expected = "Accents: 2, from the grade scale",
    )

    @Test
    fun `A grading cell without a note keeps its label`() {
        assertGradingLabel(gradingCell(), expected = "Accents: Some slight errors")
        assertGradingLabel(gradingCell(text = "Good", isFallback = true, isGradeLevel = false), expected = "Accents: Good")
    }

    @Test
    fun `The quick buttons of a grid header name the criterion and say which one is chosen`() {
        val header = GradingGridHeader.Leaf("accents", "Accents", "Grammar", "25", "10", canClear = true, quickPercent = QuickPercent.Full)
        listOf(true, false).forEach { isColumn ->
            val commands = mutableListOf<GradeStudentCommand>()
            runWith({ GradingGridHeaderCell(header, isColumn = isColumn, onCommand = commands::add) }) {
                assertQuickButtons(commands)
            }
        }
    }

    @Test
    fun `The quick buttons of the level sheet name the criterion and say which one is chosen`() {
        val sheet = checkNotNull(GradingPreviewData.quickPercentSheet(QuickPercent.Full).levelSheet)
        val commands = mutableListOf<GradeStudentCommand>()
        runWith({ GradingLevelSheetContent(levelSheet = sheet, autoAdvance = true, onCommand = commands::add) }) {
            onNodeWithContentDescription("Accents: exactly 100%").performScrollTo()
            assertQuickButtons(commands)
        }
    }

    private fun ComposeUiTest.assertQuickButtons(commands: List<GradeStudentCommand>) {
        onNodeWithContentDescription("Accents: exactly 100%").assert(isButton).assertIsSelected().performClick()
        onNodeWithContentDescription("Accents: exactly 0%").assert(isButton).assertIsNotSelected().performClick()
        waitForIdle()
        assertEquals(
            listOf(GradeStudentCommand.ClearGrade("accents"), GradeStudentCommand.SetQuickPercent("accents", QuickPercent.Zero)),
            commands,
        )
    }

    @Test
    fun `A weight row is a button that says whether it is the chosen one`() {
        var focusCount = 0
        runWith({
            WeightCriterionRow(item = weightItem("Range", isFocused = false), swatchColor = Color.Red, onFocus = { focusCount++ })
            WeightCriterionRow(item = weightItem("Accents", isFocused = true), swatchColor = Color.Red)
        }) {
            weightRow("Range").assert(isButton).assertIsNotSelected()
            weightRow("Accents").assert(isButton).assertIsSelected()

            weightRow("Range").performClick()
            assertEquals(1, focusCount)
        }
    }

    private fun ComposeUiTest.weightRow(name: String) = onNode(hasText(name) and hasClickAction())

    private val isButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    private fun assertGradingLabel(cell: GradingGridCell, expected: String) =
        runWith({ GradingGridCellButton(cell = cell, criterionName = "Accents", onCommand = {}) }) {
            onNodeWithContentDescription("Accents: ", substring = true).assertContentDescriptionEquals(expected)
        }

    @Composable
    private fun DescriptorCell(text: String, isEditing: Boolean) = DescriptorTableCell(
        text = text,
        column = DescriptorPreviewData.germanModel.columns[1],
        criterionName = "Accents",
        isEditing = isEditing,
    )

    private fun gradingCell(
        text: String = "Some slight errors",
        isFallback: Boolean = false,
        isGradeLevel: Boolean = true,
        isSelected: Boolean = false,
        enteredPercentText: String? = null,
    ) = GradingGridCell(
        criterionId = "accents",
        levelKey = "de-2",
        text = text,
        isFallback = isFallback,
        isGradeLevel = isGradeLevel,
        isSelected = isSelected,
        enteredPercentText = enteredPercentText,
    )

    private fun weightItem(name: String, isFocused: Boolean) = WeightCriterionItem(
        id = name,
        name = name,
        weightPercent = 50,
        fieldText = "50",
        isLocked = false,
        canChange = true,
        showSoleUnlockedNote = false,
        canToggleLock = true,
        maxAllowedPercent = 100,
        isFocused = isFocused,
        feedback = null,
    )

    private fun runWith(content: @Composable () -> Unit, check: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { AppTheme { Column { content() } } }
        waitForIdle()
        check()
    }
}
