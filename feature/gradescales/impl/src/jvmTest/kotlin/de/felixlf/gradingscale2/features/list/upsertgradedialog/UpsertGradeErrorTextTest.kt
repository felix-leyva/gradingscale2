package de.felixlf.gradingscale2.features.list.upsertgradedialog

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import de.felixlf.gradingscale2.entities.features.list.upsertgradedialog.UpsertGradeUIState
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test

private const val SAVE_FAILED = "The grade could not be saved. Please try again."

@OptIn(ExperimentalTestApi::class)
class UpsertGradeErrorTextTest {

    private val gradeA = Grade(namedGrade = "A", percentage = 0.9, idOfGradeScale = "s", nameOfScale = "S", uuid = "a")
    private val gradeB = Grade(namedGrade = "B", percentage = 0.8, idOfGradeScale = "s", nameOfScale = "S", uuid = "b")

    @Test
    fun invalidPercentageAndNameAreSentences() = assertSentences(
        name = " ",
        percentage = "101",
        "Enter a name for the grade.\nEnter a number from 0 to 100.",
    )

    @Test
    fun duplicatesAreSentences() = assertSentences(
        name = "B",
        percentage = "80",
        "Another grade already has this name.\nAnother grade already has this percentage.",
    )

    @Test
    fun failedSaveIsASentence_andCanBeRetried() = runComposeUiTest {
        setContent { AppTheme { UpsertGradeDialogContent(uiState = validState.copy(saveFailed = true)) } }
        waitForIdle()

        onNodeWithText(SAVE_FAILED).assertExists()
        onNodeWithText("Save changes").assertIsEnabled()
        onNodeWithText("Save as new").assertIsEnabled()
    }

    @Test
    fun noFailedSaveSentenceBeforeASaveFails() = runComposeUiTest {
        setContent { AppTheme { UpsertGradeDialogContent(uiState = validState) } }
        waitForIdle()

        onNodeWithText(SAVE_FAILED).assertDoesNotExist()
    }

    private val validState = UpsertGradeUIState(
        name = "C",
        percentage = "70",
        grade = gradeA,
        gradeScale = GradeScale("s", "S", 10.0, persistentListOf(gradeA, gradeB)),
        selectedGrade = gradeA,
    )

    private fun assertSentences(name: String, percentage: String, sentences: String) = runComposeUiTest {
        val state = UpsertGradeUIState(
            name = name,
            percentage = percentage,
            grade = gradeA,
            gradeScale = GradeScale("s", "S", 10.0, persistentListOf(gradeA, gradeB)),
            selectedGrade = gradeA,
        )
        setContent { AppTheme { UpsertGradeDialogContent(uiState = state) } }
        waitForIdle()

        onNodeWithText(sentences).assertExists()
    }
}
