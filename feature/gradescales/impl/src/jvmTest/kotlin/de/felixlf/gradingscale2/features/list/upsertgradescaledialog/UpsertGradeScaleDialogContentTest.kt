package de.felixlf.gradingscale2.features.list.upsertgradescaledialog

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import de.felixlf.gradingscale2.entities.features.list.upsertgradescaledialog.UpsertGradeScaleUIState
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

private const val SAVE_FAILED = "An error occurred while trying to save the grade scale"

@OptIn(ExperimentalTestApi::class)
class UpsertGradeScaleDialogContentTest {

    @Test
    fun failedSaveIsASentence_keepsTheName_andCanBeRetried() = runComposeUiTest {
        var saves = 0
        setContent { AppTheme { UpsertGradeScaleDialogContent(uiState = state(saveFailed = true), onSave = { saves++ }) } }
        waitForIdle()

        onNodeWithText("Oral exams").assertIsDisplayed()
        onNodeWithText(SAVE_FAILED).assertIsDisplayed()
        onNodeWithText("Save new").assertIsEnabled().performClick()
        assertEquals(1, saves)
    }

    @Test
    fun noFailedSaveSentenceBeforeASaveFails() = runComposeUiTest {
        setContent { AppTheme { UpsertGradeScaleDialogContent(uiState = state(saveFailed = false)) } }
        waitForIdle()

        onNodeWithText("Oral exams").assertIsDisplayed()
        onNodeWithText(SAVE_FAILED).assertDoesNotExist()
    }

    private fun state(saveFailed: Boolean) = UpsertGradeScaleUIState(
        existingGradeScaleNames = persistentListOf(),
        newName = "Oral exams",
        state = UpsertGradeScaleUIState.State.Loaded(UpsertGradeScaleUIState.State.Operation.Insert),
        saveFailed = saveFailed,
    )
}
