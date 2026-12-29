package de.felixlf.gradingscale2.features.list.upsertgradedialog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.list.upsertgradedialog.UpsertGradeUIState
import de.felixlf.gradingscale2.entities.models.Grade
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.utils.LocalDecimalSeparator
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test

private const val SAVE_FAILED = "The grade could not be saved. Please try again."

@OptIn(ExperimentalTestApi::class)
class UpsertGradeDialogContentTest {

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
    fun bothButtonsAreReachedByScrollingWhenTheKeyboardLeavesLittleRoom() = runComposeUiTest {
        setContent {
            AppTheme {
                // About what a phone on its side keeps above the keyboard.
                Box(Modifier.size(width = 640.dp, height = 150.dp)) {
                    UpsertGradeDialogContent(uiState = state(name = "C", percentage = "70"))
                }
            }
        }
        waitForIdle()

        onNodeWithText("Save changes").performScrollTo().assertIsDisplayed()
        onNodeWithText("Save as new").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun failedSaveIsASentence_andCanBeRetried() = runComposeUiTest {
        setContent { AppTheme { UpsertGradeDialogContent(uiState = state(name = "C", percentage = "70").copy(saveFailed = true)) } }
        waitForIdle()

        onNodeWithText(SAVE_FAILED).assertExists()
        onNodeWithText("Save changes").assertIsEnabled()
        onNodeWithText("Save as new").assertIsEnabled()
    }

    @Test
    fun noFailedSaveSentenceBeforeASaveFails() = runComposeUiTest {
        setContent { AppTheme { UpsertGradeDialogContent(uiState = state(name = "C", percentage = "70")) } }
        waitForIdle()

        onNodeWithText(SAVE_FAILED).assertDoesNotExist()
    }

    @Test
    fun failedSaveSentenceIsReachedByScrollingWhenTheKeyboardLeavesLittleRoom() = runComposeUiTest {
        setContent {
            AppTheme {
                // The same room as for the buttons: the sentence sits above them and may be scrolled out of view.
                Box(Modifier.size(width = 640.dp, height = 150.dp)) {
                    UpsertGradeDialogContent(uiState = state(name = "C", percentage = "70").copy(saveFailed = true))
                }
            }
        }
        waitForIdle()

        onNodeWithText("Save changes").performScrollTo()
        onNodeWithText(SAVE_FAILED).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun onlyThePercentageTakesTheCommaOfTheDevice() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalDecimalSeparator provides ',') {
                AppTheme { UpsertGradeDialogContent(uiState = state(name = "1.3", percentage = "70.5")) }
            }
        }
        waitForIdle()

        onNodeWithText("1.3").assertExists()
        onNodeWithText("70,5").assertExists()
    }

    private fun assertSentences(name: String, percentage: String, sentences: String) = runComposeUiTest {
        setContent { AppTheme { UpsertGradeDialogContent(uiState = state(name, percentage)) } }
        waitForIdle()

        onNodeWithText(sentences).assertExists()
    }

    private fun state(name: String, percentage: String) = UpsertGradeUIState(
        name = name,
        percentage = percentage,
        grade = gradeA,
        gradeScale = GradeScale("s", "S", 10.0, persistentListOf(gradeA, gradeB)),
        selectedGrade = gradeA,
    )
}
