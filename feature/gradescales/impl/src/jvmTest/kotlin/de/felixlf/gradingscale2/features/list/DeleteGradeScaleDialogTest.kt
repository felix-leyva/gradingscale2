package de.felixlf.gradingscale2.features.list

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.features.list.deletegradescaledialog.DeleteGradeScaleUIState
import de.felixlf.gradingscale2.entities.usecases.rubric.RubricsUsingScale
import de.felixlf.gradingscale2.features.list.components.DeleteGradeScaleDialog
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DeleteGradeScaleDialogTest {
    private var confirmed = 0

    private fun known(withLevelsOfScale: List<String> = emptyList(), withOwnLevels: List<String> = emptyList()) =
        DeleteGradeScaleUIState.Known(RubricsUsingScale(withLevelsOfScale.toImmutableList(), withOwnLevels.toImmutableList()))

    private fun onDialog(uiState: DeleteGradeScaleUIState, check: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = 400, height = 700) {
            setContent { AppTheme { DeleteGradeScaleDialog(uiState = uiState, onConfirm = { confirmed++ }, onDismiss = {}) } }
            waitForIdle()
            check()
        }

    @Test
    fun `No graded rubric - the deletion is for good`() = onDialog(known()) {
        onNodeWithText(FOR_GOOD, substring = true).assertIsDisplayed()
        onNodeWithText("no results", substring = true).assertDoesNotExist()
        onNodeWithText("Delete").performClick()
        assertEquals(1, confirmed)
    }

    @Test
    fun `Graded rubrics are named and the scale can still be deleted`() =
        onDialog(known(withLevelsOfScale = listOf("Oral exam", " "), withOwnLevels = listOf("Essay"))) {
            listOf("Oral exam", "Name missing", "Essay").forEach { onNodeWithText(it).assertIsDisplayed() }
            onNodeWithText("these rubrics", substring = true).assertIsDisplayed()
            onNodeWithText("choose another scale", substring = true).assertIsDisplayed()
            onNodeWithText(FOR_GOOD, substring = true).assertDoesNotExist()
            onNodeWithText("Delete").performClick()
            assertEquals(1, confirmed)
        }

    @Test
    fun `Another scale is only named as a way out for rubrics with own levels`() =
        onDialog(known(withLevelsOfScale = listOf("Oral exam"))) {
            onNodeWithText("choose another scale", substring = true).assertDoesNotExist()
        }

    /** Alone on the scale they keep no copy of it. */
    @Test
    fun `Rubrics with own levels are not promised that the scale can be restored`() =
        onDialog(known(withOwnLevels = listOf("Essay"))) {
            onNodeWithText("choose another scale", substring = true).assertIsDisplayed()
            onNodeWithText("restore", substring = true).assertDoesNotExist()
        }

    @Test
    fun `Many rubrics leave the buttons on screen`() = onDialog(known(withLevelsOfScale = (1..60).map { "Rubric $it" })) {
        onNodeWithText("Delete").assertIsDisplayed()
        onNodeWithText("Cancel").assertIsDisplayed()
    }

    @Test
    fun `The button waits for the names`() = onDialog(DeleteGradeScaleUIState.Loading) {
        onNodeWithText("Delete").assertIsNotEnabled()
        onNodeWithText(FOR_GOOD, substring = true).assertDoesNotExist()
    }

    @Test
    fun `Unknown rubrics are never taken for none`() = onDialog(DeleteGradeScaleUIState.CannotTell) {
        onNodeWithText("Couldn't check", substring = true).assertIsDisplayed()
        onNodeWithText(FOR_GOOD, substring = true).assertDoesNotExist()
        onNodeWithText("Delete").assertIsEnabled()
    }

    private companion object {
        const val FOR_GOOD = "cannot be undone"
    }
}
