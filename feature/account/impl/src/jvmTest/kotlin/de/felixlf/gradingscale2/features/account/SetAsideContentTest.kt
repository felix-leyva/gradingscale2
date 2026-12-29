package de.felixlf.gradingscale2.features.account

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.account.common.setAsideGrade
import de.felixlf.gradingscale2.entities.sync.SyncCollectionType
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrade
import de.felixlf.gradingscale2.features.account.syncchanges.SetAsideContent
import de.felixlf.gradingscale2.features.account.syncchanges.previewRowKey
import de.felixlf.gradingscale2.features.account.syncchanges.previewSetAside
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the screen of the set-aside grades says, and what its actions do. */
@OptIn(ExperimentalTestApi::class)
class SetAsideContentTest {
    private val openedRubrics = mutableListOf<String>()
    private var kept = 0
    private var deletions = 0

    private fun listOfGrades(vararg grades: SetAsideGrade, rubricName: String? = "Oral exam") = SyncNotice.GradesSetAside(
        id = 1,
        subject = previewRowKey(SyncCollectionType.Rubrics, "r"),
        device = null,
        rubricName = rubricName,
        grades = grades.toList().toImmutableList(),
        isSeen = false,
    )

    private fun ComposeUiTest.show(setAside: SyncNotice.GradesSetAside, widthDp: Int = 390, fontScale: Float = 1f) = setContent {
        CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
            AppTheme {
                SetAsideContent(
                    setAside = setAside,
                    modifier = Modifier.width(widthDp.dp),
                    onOpenRubric = { openedRubrics += it },
                    onKeep = { kept++ },
                    onDelete = { deletions++ },
                )
            }
        }
    }

    private fun ComposeUiTest.assertTexts(vararg texts: String) = texts.forEach { onNodeWithText(it).assertExists() }

    private fun ComposeUiTest.assertButton(text: String) = onNodeWithText(text)
        .assertHasClickAction()
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))

    @Test
    fun theScreenOfTheDesign() = runComposeUiTest {
        show(previewSetAside(id = 1, isSeen = false))

        assertTexts(
            "2 grades set aside",
            "The criterion “Pronunciation” of “Oral exam” could no longer be graded, " +
                "because the criteria were changed on this or another device. " +
                "These grades do not count in any result.",
            "To use them again, enter them again. If the rubric has no criterion for them, add one first.",
        )
        // One card is one thing for a screen reader.
        onNode(hasText("Jonas Weber") and hasText("Pronunciation") and hasText("Clear, small slips") and hasText("2")).assertExists()
        onNode(hasText("Mia Schulz") and hasText("Pronunciation") and hasText("Very clear") and hasText("1")).assertExists()
        onNodeWithText("Term 1 oral").assertDoesNotExist()
        listOf("Open rubric", "Keep for later", "Delete these 2 grades…").forEach { assertButton(it) }
    }

    @Test
    fun oneGradeIsSaidAsOne() = runComposeUiTest {
        show(listOfGrades(setAsideGrade()))

        assertTexts(
            "1 grade set aside",
            "The criterion “Style” of “Oral exam” could no longer be graded, " +
                "because the criteria were changed on this or another device. " +
                "This grade does not count in any result.",
            "To use it again, enter it again. If the rubric has no criterion for it, add one first.",
            "Delete this grade…",
        )
    }

    @Test
    fun severalCriteriaAreNotNamedInTheIntroduction() = runComposeUiTest {
        show(listOfGrades(setAsideGrade(criterionId = "c1"), setAsideGrade(criterionId = "c2", criterionName = "Content")))

        assertTexts(
            "Some criteria of “Oral exam” could no longer be graded, because the criteria were changed on this or another device. " +
                "These grades do not count in any result.",
            "To use them again, enter them again. If the rubric has no criteria for them, add them first.",
        )
        onNode(hasText("Style")).assertExists()
        onNode(hasText("Content")).assertExists()
    }

    @Test
    fun namesWhichNobodyKnowsAreSaidAsSuch() = runComposeUiTest {
        show(listOfGrades(setAsideGrade(criterionName = null, levelName = null, percent = null), rubricName = null))

        assertTexts(
            "A criterion of a rubric could no longer be graded, because the criteria were changed on this or another device. " +
                "This grade does not count in any result.",
        )
        onNode(hasText("Ada") and hasText("Unknown criterion") and hasContentDescription("This grade cannot be shown")).assertExists()
    }

    @Test
    fun aBlankCriterionNameIsAnUnknownOne() = runComposeUiTest {
        show(listOfGrades(setAsideGrade(criterionName = " ")))

        assertTexts(
            "A criterion of “Oral exam” could no longer be graded, because the criteria were changed on this or another device. " +
                "This grade does not count in any result.",
        )
        onNode(hasText("Ada") and hasText("Unknown criterion")).assertExists()
    }

    /** No other screen shows the text any more, so nothing of it may be cut off. */
    @Test
    fun aLongDescriptorIsShownInFull_alsoWithLargeText() = runComposeUiTest {
        val descriptor = "Speaks clearly and stresses the words with confidence, also in longer sentences. ".repeat(8).trim()
        show(listOfGrades(setAsideGrade(levelText = descriptor)), widthDp = 320, fontScale = 2f)

        val layouts = mutableListOf<TextLayoutResult>()
        onNodeWithText(descriptor, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }

        assertTrue(layouts.single().lineCount > 4)
        assertFalse(layouts.single().hasVisualOverflow)
        assertFalse(layouts.single().isLineEllipsized(layouts.single().lineCount - 1))
    }

    @Test
    fun aTypedPercentageStandsWithTheLevel_andADamagedGradeAsAQuestionMark() = runComposeUiTest {
        show(
            listOfGrades(
                setAsideGrade(studentName = "Exact", percent = 0.87, exactPercent = 0.87),
                setAsideGrade(studentId = "b", studentName = "Damaged", percent = null, exactPercent = 7.0),
                setAsideGrade(studentId = "c", studentName = "No level", levelName = null, percent = 0.5),
            ),
        )

        onNode(hasText("Exact") and hasText("Good · 87%")).assertExists()
        onNode(hasText("Damaged") and hasContentDescription("This grade cannot be shown")).assertExists()
        onNode(hasText("No level") and hasText("50%")).assertExists()
    }

    @Test
    fun gradesOfSeveralEvaluationsNameTheirEvaluation() = runComposeUiTest {
        show(
            listOfGrades(
                setAsideGrade(evaluationId = "e1", evaluationName = "Term 1"),
                setAsideGrade(evaluationId = "e2", evaluationName = "Term 2"),
            ),
        )

        onNode(hasText("Ada") and hasText("Term 1")).assertExists()
        onNode(hasText("Ada") and hasText("Term 2")).assertExists()
    }

    @Test
    fun theActionsDoWhatTheySay() = runComposeUiTest {
        show(previewSetAside(id = 1, isSeen = false))

        onNodeWithText("Open rubric").performClick()
        onNodeWithText("Keep for later").performClick()
        onNodeWithText("Delete these 2 grades…").performClick()

        assertEquals(listOf("r"), openedRubrics)
        assertEquals(listOf(1, 1), listOf(kept, deletions))
    }

    @Test
    fun atASmallWidthAndTwiceTheTextSize_everyActionIsReached() = runComposeUiTest {
        val long = setAsideGrade(
            studentName = "Maximiliane-Charlotte Hohenzollern-Schwarzenberg",
            criterionName = "Aussprache und Betonung im zusammenhängenden Vortrag",
            levelName = "Sehr gut mit Auszeichnung",
        )
        show(listOfGrades(long), widthDp = 320, fontScale = 2f)

        listOf("Open rubric", "Keep for later", "Delete this grade…").forEach {
            onNode(hasScrollToNodeAction()).performScrollToNode(hasText(it))
            onNodeWithText(it).assertIsDisplayed()
        }
    }
}
