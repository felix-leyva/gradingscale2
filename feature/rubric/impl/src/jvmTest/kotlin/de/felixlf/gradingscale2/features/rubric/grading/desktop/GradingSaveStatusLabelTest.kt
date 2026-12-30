package de.felixlf.gradingscale2.features.rubric.grading.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradingSaveStatus
import de.felixlf.gradingscale2.entities.usecases.sync.SyncWord
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class GradingSaveStatusLabelTest {
    /** TalkBack announces a live region again when its node is a new one. */
    @Test
    fun `the sync word changes inside the same live region, which keeps saying Saved`() = runComposeUiTest {
        var syncWord by mutableStateOf<SyncWord>(SyncWord.Unsaid)
        setContent { AppTheme { GradingSaveStatusLabel(GradingSaveStatus.Saved, syncWord = syncWord) } }
        fun savedNode() = onNodeWithText("Saved").fetchSemanticsNode().id
        val first = savedNode()

        listOf(SyncWord.Synced, SyncWord.OnlyHere(waitingChanges = 3), SyncWord.Unsaid).forEach {
            syncWord = it
            waitForIdle()

            assertEquals(first, savedNode(), "$it")
        }
    }
}
