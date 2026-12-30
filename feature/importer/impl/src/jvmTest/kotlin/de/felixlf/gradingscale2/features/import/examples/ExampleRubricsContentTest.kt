package de.felixlf.gradingscale2.features.import.examples

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import de.felixlf.gradingscale2.entities.features.examples.ExampleListState
import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsCommand
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ExampleRubricsContentTest {
    private val loaded = ExampleListState.Loaded(ExamplePreviewData.examples)

    @Test
    fun `The privacy policy can be read in every state`() =
        listOf(ExampleListState.Loading, ExampleListState.Empty, ExampleListState.Failed, loaded).forEach { list ->
            runDesktopComposeUiTest(width = 400, height = 800) {
                setContent { AppTheme { ExampleRubricsContent(list, onCommand = {}) } }

                onNodeWithText("Privacy policy").assertIsDisplayed()
            }
        }

    @Test
    fun `Nothing there yet and a failure say different things, and both offer Retry`() = mapOf(
        ExampleListState.Empty to "No example rubrics are available yet.",
        ExampleListState.Failed to "The example rubrics could not be loaded.",
    ).forEach { (list, text) ->
        val commands = mutableListOf<ExampleRubricsCommand>()
        runDesktopComposeUiTest(width = 400, height = 800) {
            setContent { AppTheme { ExampleRubricsContent(list, onCommand = commands::add) } }

            onNodeWithText(text).assertIsDisplayed()
            onNodeWithText("Retry").performClick()

            assertEquals(listOf<ExampleRubricsCommand>(ExampleRubricsCommand.Retry), commands)
        }
    }

    @Test
    fun `A tap opens the example of that row`() {
        val commands = mutableListOf<ExampleRubricsCommand>()
        runDesktopComposeUiTest(width = 400, height = 800) {
            setContent { AppTheme { ExampleRubricsContent(loaded, onCommand = commands::add) } }

            onNodeWithText("Argumentative text").performClick()

            assertEquals(listOf<ExampleRubricsCommand>(ExampleRubricsCommand.Open(ExamplePreviewData.examples[1])), commands)
        }
    }
}
