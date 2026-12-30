package de.felixlf.gradingscale2.features.import.examples

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.examples.ExamplePreviewState
import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsCommand
import de.felixlf.gradingscale2.entities.features.examples.ExampleScaleState
import de.felixlf.gradingscale2.entities.usecases.rubric.ImportExampleError
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ExampleRubricPreviewTest {
    private val ready = ExamplePreviewState(ExamplePreviewData.oralPresentation, ExampleScaleState.Chosen("s", "Points"))
    private val commands = mutableListOf<ExampleRubricsCommand>()

    private fun show(preview: ExamplePreviewState, width: Int = 390, fontScale: Float = 1f, check: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = 800, height = 800) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                    AppTheme {
                        Box(Modifier.size(width.dp, 640.dp)) { ExampleRubricPreview(preview, onCommand = commands::add) }
                    }
                }
            }
            waitForIdle()
            check()
        }

    @Test
    fun `It says that the example is not official, and on which scale the copy will be`() = show(ready) {
        onNodeWithText("Oral presentation").assertIsDisplayed()
        onNodeWithText("not endorsed by any school or authority", substring = true).assertIsDisplayed()
        onNodeWithText("Grade scale: Points. You can change it in the rubric.").assertIsDisplayed()
    }

    @Test
    fun `Every text can be read, and the buttons stay in view meanwhile`() = show(ready) {
        onNodeWithText("from 85%").performScrollTo().assertIsDisplayed()
        onNodeWithText("60%").performScrollTo().assertIsDisplayed()
        ready.example.criteria.flatMap { it.texts }.forEach { onNodeWithText(it).performScrollTo().assertIsDisplayed() }

        onNodeWithText("Oral presentation").assertIsNotDisplayed()
        onNodeWithText("Import").assertIsDisplayed()
        onNodeWithText("Cancel").assertIsDisplayed()
    }

    @Test
    fun `The buttons fit on a small phone with the largest text, also below a message`() =
        show(ready.copy(error = ImportExampleError.NotSaved), width = 320, fontScale = 2f) {
            onNodeWithText("The rubric could not be saved. Try again.").assertIsDisplayed()
            onNodeWithText("Cancel").assertIsDisplayed()
            onNodeWithText("Import").assertIsDisplayed().performClick()

            assertEquals(listOf<ExampleRubricsCommand>(ExampleRubricsCommand.Import), commands)
        }

    @Test
    fun `Without a scale it cannot be imported, only left`() = show(ready.copy(scale = ExampleScaleState.Missing)) {
        onNodeWithText("Add a grade scale first.").assertIsDisplayed()
        onNodeWithText("Import").assertIsNotEnabled()
        onNodeWithText("Cancel").assertIsEnabled().performClick()

        assertEquals(listOf<ExampleRubricsCommand>(ExampleRubricsCommand.Close), commands)
    }
}
