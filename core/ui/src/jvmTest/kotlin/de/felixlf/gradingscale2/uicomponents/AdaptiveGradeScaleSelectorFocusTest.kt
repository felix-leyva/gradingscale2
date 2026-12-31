package de.felixlf.gradingscale2.uicomponents

import androidx.compose.material3.Text
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.models.GradeScaleNameAndId
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.persistentListOf
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import kotlin.test.Test
import kotlin.test.assertFalse

@OptIn(ExperimentalTestApi::class)
class AdaptiveGradeScaleSelectorFocusTest {
    /** Compose does not throw for a focus request that reaches nothing: it only prints a warning. */
    @Test
    fun `Showing the panes prints no focus warning`() {
        val output = standardOutputOf {
            runDesktopComposeUiTest {
                setContent {
                    AppTheme {
                        AdaptiveGradeScaleSelector(
                            items = persistentListOf(GradeScaleNameAndId("School", "1")),
                            selectedItemId = "1",
                            onSelectionChange = {},
                        ) { Text("Detail") }
                    }
                }
                waitForIdle()
            }
        }

        assertFalse("FocusRequester is not initialized" in output, output)
    }

    private fun standardOutputOf(block: () -> Unit): String {
        val original = System.out
        val captured = ByteArrayOutputStream()
        System.setOut(PrintStream(captured, true))
        try {
            block()
        } finally {
            System.setOut(original)
        }
        return captured.toString()
    }
}
