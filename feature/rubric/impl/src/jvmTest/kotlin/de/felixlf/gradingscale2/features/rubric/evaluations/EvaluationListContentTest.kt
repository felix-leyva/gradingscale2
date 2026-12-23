package de.felixlf.gradingscale2.features.rubric.evaluations

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationFilter
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationFilterOption
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationGroup
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListItem
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListSection
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListUIState
import de.felixlf.gradingscale2.entities.features.rubric.students.NextStudent
import de.felixlf.gradingscale2.features.rubric.students.EvaluationPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class EvaluationListContentTest {
    private val log = mutableListOf<String>()
    private var uiState by mutableStateOf(EvaluationPreviewData.list())

    @Test
    fun `The card opens the evaluation and its button the next student`() = runList {
        onNode(hasText("Class 9b · 4 of 11 students done", substring = true)).performClick()
        onNodeWithContentDescription("Continue Term 1 oral, 9b, with Jonas Weber").performClick()
        onNodeWithContentDescription("Start Term 1 oral, 9a, with Clara Neumann").performClick()

        assertEquals(listOf("open e1", "grade e1 next-e1", "grade e5 next-e5"), log)
    }

    @Test
    fun `No button when all are done, nobody is there or the progress is unknown`() = runList(height = 1400) {
        onNodeWithText("Oral exam retake").assertIsDisplayed()
        onNodeWithText("Name missing").assertIsDisplayed()
        onNodeWithText("Vocabulary test").assertIsDisplayed()
        onAllNodes(hasContentDescription("Continue", substring = true)).assertCountEquals(1)
        onAllNodes(hasContentDescription("Start", substring = true)).assertCountEquals(2)
    }

    @Test
    fun `The groups are headings`() = runList(height = 1400) {
        listOf("IN PROGRESS", "NOT STARTED", "DONE").forEach { onNodeWithText(it).assert(isHeading()) }
    }

    @Test
    fun `The chips say which one is chosen and choose another one`() = runList {
        val isRadioButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        onNodeWithText("All").assertIsSelected().assert(isRadioButton)
        onNodeWithText("9b").assertIsNotSelected().assert(isRadioButton).performClick()
        onNodeWithText("Archived").assertDoesNotExist()
        assertEquals(listOf("choose OfClass(classId=class-9b)"), log)
    }

    @Test
    fun `A restored choice far to the right is on screen`() {
        val options = EvaluationPreviewData.manyFilterOptions
        uiState = EvaluationPreviewData.list(
            filterOptions = options.map {
                it.copy(isSelected = it.filter == EvaluationFilter.Archived)
            }.toImmutableList(),
        )
        runList { onNodeWithText("Archived").assertIsDisplayed().assertIsSelected() }
    }

    @Test
    fun `Only archived evaluations are not an empty list`() {
        uiState = EvaluationPreviewData.listOnlyArchived
        runList {
            onNodeWithText("No evaluations yet").assertDoesNotExist()
            onNodeWithText("No evaluations of current classes").assertIsDisplayed()
            onNodeWithText("Archived").performClick()
            assertEquals(listOf("choose Archived"), log)
        }
    }

    @Test
    fun `At 200 percent text every button is still there`() = runList(width = 320, height = 640, fontScale = 2f) {
        onNode(hasScrollToIndexAction() and !hasContentDescription("Filter by class"))
            .performScrollToNode(hasContentDescription("Start Term 1 oral, 9a, with Clara Neumann"))
        onNodeWithContentDescription("Start Term 1 oral, 9a, with Clara Neumann").assertIsDisplayed()
    }

    /** Keys must be unique in a list with every group, and only the visible rows are composed. */
    @Test
    fun `A thousand evaluations scroll to the last one`() {
        uiState = largeList(1_000)
        runList {
            onAllNodes(hasText("Evaluation", substring = true)).fetchSemanticsNodes().let { check(it.size < 30) }
            onNode(hasScrollToIndexAction() and !hasContentDescription("Filter by class"))
                .performScrollToNode(hasText("Evaluation Done 332"))
            onNodeWithText("Evaluation Done 332").assertIsDisplayed()
        }
    }

    private fun largeList(count: Int): EvaluationListUIState {
        val sections = EvaluationGroup.entries.map { group ->
            EvaluationListSection(
                group,
                List(count / EvaluationGroup.entries.size) {
                    EvaluationListItem("$group-$it", "Evaluation $group $it", "9b", group, 30, 3, NextStudent("s", "Anna"))
                }.toImmutableList(),
            )
        }.toImmutableList()
        return EvaluationPreviewData.list(sections, persistentListOf(EvaluationFilterOption(EvaluationFilter.All, isSelected = true)))
    }

    private fun runList(width: Int = 400, height: Int = 800, fontScale: Float = 1f, block: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = width, height = height) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                    AppTheme {
                        EvaluationListContent(
                            uiState = uiState,
                            layout = AdaptiveLayout.Phone,
                            snackbarHostState = remember { SnackbarHostState() },
                            callbacks = EvaluationListCallbacks(
                                onOpen = { log += "open $it" },
                                onStartGrading = { evaluationId, studentId -> log += "grade $evaluationId $studentId" },
                                onChooseFilter = { log += "choose $it" },
                            ),
                        )
                    }
                }
            }
            waitForIdle()
            block()
        }
}
