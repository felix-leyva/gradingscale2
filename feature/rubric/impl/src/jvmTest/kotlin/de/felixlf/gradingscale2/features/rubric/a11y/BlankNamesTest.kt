package de.felixlf.gradingscale2.features.rubric.a11y

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGrid
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGridHeader
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingGridRow
import de.felixlf.gradingscale2.entities.features.rubric.wizard.GradeScaleSummary.LevelLabel
import de.felixlf.gradingscale2.entities.features.rubric.wizard.MissingDescriptorsSummary
import de.felixlf.gradingscale2.entities.features.rubric.wizard.ReviewSummary
import de.felixlf.gradingscale2.features.rubric.components.levels.CustomLevelRowItem
import de.felixlf.gradingscale2.features.rubric.components.levels.LevelsPreviewData
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationListCallbacks
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationListContent
import de.felixlf.gradingscale2.features.rubric.evaluations.NewEvaluationTitle
import de.felixlf.gradingscale2.features.rubric.grading.desktop.GradingDesktopPreviewData
import de.felixlf.gradingscale2.features.rubric.grading.desktop.GradingGridCellsRow
import de.felixlf.gradingscale2.features.rubric.students.EvaluationPreviewData
import de.felixlf.gradingscale2.features.rubric.wizard.ReviewMissingBanner
import de.felixlf.gradingscale2.features.rubric.wizard.ReviewSummaryCard
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test

/** Blank names never block, so every text that is built from a name has to say that it is missing. */
@OptIn(ExperimentalTestApi::class)
class BlankNamesTest {
    private val doneWithUnnamedRubric = EvaluationPreviewData.listSections.last().run {
        copy(items = items.map { it.copy(rubricName = " ") }.toImmutableList())
    }

    @Test
    fun `The review banner names a criterion without a name`() = runWith({
        ReviewMissingBanner(
            summary = MissingDescriptorsSummary(
                totalEmpty = 5,
                entries = persistentListOf(entry("Accents", "6"), entry("", "5", "6"), entry("  ", "4", "5")),
                moreCriteriaCount = 0,
                isGradeMode = true,
            ),
            descriptorTotal = 36,
            onFillIn = {},
        )
    }) {
        onNodeWithText(
            "Accents: grade 6 · Name missing: grade 5, grade 6 · Name missing: grade 4, grade 5. " +
                "You can save now and fill them in later.",
        ).assertIsDisplayed()
    }

    @Test
    fun `The review banner names an empty level without a name`() = runWith({
        ReviewMissingBanner(
            summary = MissingDescriptorsSummary(
                totalEmpty = 2,
                entries = persistentListOf(entry("Accents", "Good", "")),
                moreCriteriaCount = 0,
                isGradeMode = false,
            ),
            descriptorTotal = 24,
            onFillIn = {},
        )
    }) { onNodeWithText("Accents: Good, Name missing. You can save now and fill them in later.").assertIsDisplayed() }

    @Test
    fun `The review summary names a level without a name`() = runWith({
        ReviewSummaryCard(
            summary = ReviewSummary(
                name = "Oral exam",
                subject = null,
                scaleName = "Grundschule",
                mainCount = 1,
                leafCount = 1,
                levelCount = 2,
                customLevels = persistentListOf(LevelLabel("Good", 60, 100), LevelLabel(" ", 0, 60)),
            ),
        )
    }) { onNodeWithText("2 custom levels: Good 60–100% · Name missing 0–60%").assertIsDisplayed() }

    @Test
    fun `The evaluation list names a rubric without a name`() = runWith({
        EvaluationListContent(
            uiState = EvaluationPreviewData.list(persistentListOf(doneWithUnnamedRubric)),
            isRubricOpen = false,
            layout = AdaptiveLayout.Phone,
            snackbarHostState = remember { SnackbarHostState() },
            callbacks = EvaluationListCallbacks(),
        )
    }) { onNodeWithText("Class 9b · Name missing · 11 of 11 students done", substring = true).assertExists() }

    @Test
    fun `A new evaluation names a rubric without a name`() =
        runWith({ NewEvaluationTitle(rubricName = "", fontSize = 22.sp, lineHeight = 28.sp) }) {
            onNodeWithText("Rubric “Name missing”").assertIsDisplayed()
        }

    @Test
    fun `A grading cell names a criterion without a name`() = runWith({ CellsRow(GradingDesktopPreviewData.germanGrid) }) {
        onNodeWithContentDescription("Name missing: Wide, precise, topic-specific vocabulary").assertIsDisplayed()
        onNodeWithContentDescription("Name missing: exactly 100%").assertIsDisplayed()
    }

    @Test
    fun `A swapped grading cell names a criterion without a name`() = runWith({ CellsRow(GradingDesktopPreviewData.swappedGrid) }) {
        onNodeWithContentDescription("Name missing: ", substring = true).assertIsDisplayed()
    }

    @Test
    fun `Remove level says the number of a level without a name`() = runWith({
        val row = LevelsPreviewData.grundschuleSplit.customRows[1]
        CustomLevelRowItem(row = row.copy(number = 3, name = " "))
        CustomLevelRowItem(row = row.copy(number = 4, name = "Good"))
    }) {
        onNodeWithContentDescription("Remove level 3").assertIsDisplayed()
        onNodeWithContentDescription("Remove level Good").assertExists()
    }

    private fun entry(name: String, vararg levels: String) =
        MissingDescriptorsSummary.Entry(
            criterionName = name,
            emptyLevelLabels = levels.toList().toImmutableList(),
            emptyCount = levels.size,
        )

    /** The first row with one cell, whose criterion has no name, in either orientation. */
    @Composable
    private fun CellsRow(grid: GradingGrid) {
        val row = grid.rows.filterIsInstance<GradingGridRow.Cells>().first()
        GradingGridCellsRow(
            row = GradingGridRow.Cells(header = row.header.withoutName(), cells = row.cells.take(1).toImmutableList()),
            columns = grid.columns.map { it.withoutName() }.toImmutableList(),
            scroll = rememberScrollState(),
            onCommand = {},
        )
    }

    private fun GradingGridHeader.withoutName(): GradingGridHeader = if (this is GradingGridHeader.Leaf) copy(name = "") else this

    private fun runWith(content: @Composable () -> Unit, check: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { AppTheme { Column { content() } } }
        waitForIdle()
        check()
    }
}
