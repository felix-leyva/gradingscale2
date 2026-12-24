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
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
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
    private var isRubricOpen by mutableStateOf(false)

    @Test
    fun `The card opens the evaluation and its button the next student`() = runList {
        onNode(hasText("Class 9b · Oral exam · 4 of 11 students done", substring = true)).performClick()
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

    /** A mouse wheel cannot move a line sideways, so from 600 dp on every chip has to be there without scrolling. */
    @Test
    fun `The chips are one line below 600 dp and wrap from there on`() {
        uiState = EvaluationPreviewData.list(filterOptions = EvaluationPreviewData.manyFilterOptions)
        runList(width = 599) { onNodeWithText("Archived").assertDoesNotExist() }
        listOf(600, 919).forEach { width ->
            runList(width = width) {
                onNodeWithText("Archived").assertIsDisplayed()
                val chips = onAllNodes(isSelectable()).fetchSemanticsNodes().sortedWith(
                    compareBy({ it.boundsInRoot.top }, { it.boundsInRoot.left }),
                )
                assertEquals(EvaluationPreviewData.manyFilterOptions.size, chips.size)
                assertEquals("Archived", chips.last().config[SemanticsProperties.Text].single().text)
            }
        }
    }

    @Test
    fun `The list stays where it was when its topmost row is finished`() {
        uiState = listWithDone()
        runList {
            list().performScrollToIndex(TOP_INDEX)
            val top = topOf(4)
            uiState = listWithDone(4)
            waitForIdle()
            assertEquals(top, topOf(5))
            onNodeWithText("Evaluation 4").assertDoesNotExist()
        }
    }

    @Test
    fun `The list stays where it was when another row is finished`() {
        uiState = listWithDone()
        runList {
            list().performScrollToIndex(TOP_INDEX)
            val top = topOf(4)
            uiState = listWithDone(6)
            waitForIdle()
            assertEquals(top, topOf(4))
            onNodeWithText("Evaluation 6").assertDoesNotExist()
        }
    }

    @Test
    fun `The list stays at its very top when the first row is finished`() {
        uiState = listWithDone()
        runList {
            val top = topOf(0)
            uiState = listWithDone(0)
            waitForIdle()
            assertEquals(top, topOf(1))
            onNodeWithText("All").assertIsDisplayed()
        }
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
    fun `It is the first screen of its part, so it has a title and no arrow`() = AdaptiveLayout.entries.forEach { layout ->
        runList(layout = layout) {
            onNodeWithText("Evaluations").assert(isHeading()).assertIsDisplayed()
            onNode(hasContentDescription("Back", substring = true)).assertDoesNotExist()
        }
    }

    @Test
    fun `With a rubric the empty list offers a new evaluation`() {
        uiState = EvaluationPreviewData.listEmpty
        runList {
            onNodeWithText("No evaluations yet").assertIsDisplayed()
            onNodeWithText("New rubric").assertDoesNotExist()
            onNodeWithContentDescription("New evaluation").performClick()
            assertEquals(listOf("new evaluation"), log)
        }
    }

    /** The form would offer no rubric. */
    @Test
    fun `Without a usable rubric the empty list offers only a new rubric`() {
        uiState = EvaluationPreviewData.listWithoutRubric
        runList {
            onNodeWithText("No evaluations yet").assertIsDisplayed()
            onNodeWithContentDescription("New evaluation").assertDoesNotExist()
            onNodeWithText("New rubric").performClick()

            isRubricOpen = true
            waitForIdle()
            onNodeWithText("New rubric").assertDoesNotExist()
            onNodeWithText("Continue in Rubrics").performClick()

            assertEquals(listOf("new rubric", "new rubric"), log)
        }
    }

    /** What is left of a small phone upright, on its side, and of split screen. */
    @Test
    fun `At 200 percent text the button of the empty list can be reached`() {
        uiState = EvaluationPreviewData.listWithoutRubric
        isRubricOpen = true
        listOf(320 to 464, 520 to 312, 300 to 352).forEach { (width, height) ->
            runList(width = width, height = height, fontScale = 2f) {
                onNodeWithText("Continue in Rubrics").performScrollTo().assertIsDisplayed()
            }
        }
    }

    @Test
    fun `While loading there is nothing to tap`() {
        uiState = EvaluationListUIState.Loading
        runList {
            onNodeWithContentDescription("New evaluation").assertDoesNotExist()
            onNodeWithText("New rubric").assertDoesNotExist()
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

    private fun ComposeUiTest.list() = onNode(hasScrollToIndexAction() and !hasContentDescription("Filter by class"))

    private fun ComposeUiTest.topOf(number: Int) = onNodeWithText("Evaluation $number").assertIsDisplayed().getBoundsInRoot().top

    /** 40 evaluations in progress; those in [doneNumbers] are in "Done", behind the others. */
    private fun listWithDone(vararg doneNumbers: Int): EvaluationListUIState {
        val sections = (0 until 40)
            .map { number ->
                val group = if (number in doneNumbers) EvaluationGroup.Done else EvaluationGroup.InProgress
                item("e$number", "Evaluation $number", group)
            }
            .groupBy { it.group }
            .map { (group, items) -> EvaluationListSection(group, items.toImmutableList()) }
            .sortedBy { it.group }
        return EvaluationPreviewData.list(sections.toImmutableList())
    }

    private fun item(id: String, name: String, group: EvaluationGroup) = EvaluationListItem(
        id = id,
        name = name,
        className = "9b",
        rubricName = "Oral exam",
        group = group,
        studentCount = 30,
        doneCount = 3,
        nextStudent = NextStudent("s", "Anna"),
    )

    private fun largeList(count: Int): EvaluationListUIState {
        val sections = EvaluationGroup.entries.map { group ->
            EvaluationListSection(
                group,
                List(count / EvaluationGroup.entries.size) {
                    item("$group-$it", "Evaluation $group $it", group)
                }.toImmutableList(),
            )
        }.toImmutableList()
        return EvaluationPreviewData.list(sections, persistentListOf(EvaluationFilterOption(EvaluationFilter.All, isSelected = true)))
    }

    private fun runList(
        width: Int = 400,
        height: Int = 800,
        fontScale: Float = 1f,
        layout: AdaptiveLayout = AdaptiveLayout.Phone,
        block: ComposeUiTest.() -> Unit,
    ) = runDesktopComposeUiTest(width = width, height = height) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                AppTheme {
                    EvaluationListContent(
                        uiState = uiState,
                        isRubricOpen = isRubricOpen,
                        layout = layout,
                        snackbarHostState = remember { SnackbarHostState() },
                        callbacks = EvaluationListCallbacks(
                            onNewEvaluation = { log += "new evaluation" },
                            onNewRubric = { log += "new rubric" },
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

    private companion object {
        /** Chips, title of the group, evaluations 0 to 3: evaluation 4 is the topmost row. */
        const val TOP_INDEX = 6
    }
}
