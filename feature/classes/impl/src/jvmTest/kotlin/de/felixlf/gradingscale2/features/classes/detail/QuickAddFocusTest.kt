package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassUIState
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * Desktop and web give a clickable the focus on press; a suggestion's row must not keep the field's. Focus that Tab
 * moves out of the field must be visible, also after a click, which hides the focus highlight (#277).
 */
@OptIn(ExperimentalTestApi::class)
class QuickAddFocusTest {
    private val typed = ClassesPreviewData.quickAddSo
    private var uiState by mutableStateOf(typed)
    private val adds = mutableListOf<ClassCommand>()

    private val suggestion = hasText(typed.quickAdd.suggestions.first().name)
    private val newStudentRow = hasText("as a new student", substring = true)

    /** Like ClassQuickAdd: an accepted add clears the query at once, so its row leaves the screen. */
    private fun onCommand(command: ClassCommand) {
        if (command !is ClassCommand.AddSuggestion && command !is ClassCommand.QuickAddNew) return
        adds += command
        uiState = uiState.copy(quickAdd = ClassesPreviewData.classNineB.quickAdd.copy(clearCount = adds.size))
    }

    private fun ComposeUiTest.show(content: @Composable (ClassUIState) -> Unit) {
        setContent { AppTheme { content(uiState) } }
        waitForIdle()
    }

    private fun ComposeUiTest.showDesktop() = show { QuickAddSection(uiState = it, onCommand = ::onCommand, isDesktop = true) }

    private fun ComposeUiTest.showPhone() = show { QuickAddGroup(uiState = it, onCommand = ::onCommand) }

    private fun ComposeUiTest.field() = onNode(hasSetTextAction())

    private fun ComposeUiTest.focusField() {
        field().performClick()
        field().assertIsFocused()
    }

    private fun ComposeUiTest.tabToSuggestion() {
        focusField()
        field().performKeyInput { pressKey(Key.Tab) }
        onNode(suggestion).assertIsFocused()
    }

    /** The background between the name at the start and "Add" at the end, where only a highlight changes the colour. */
    private fun ComposeUiTest.backgroundOf(matcher: SemanticsMatcher): Color =
        onNode(matcher).captureToImage().toPixelMap().run { this[width / 4 * 3, height / 2] }

    @Test
    fun `tab from the clicked field marks the suggestion and nothing else`() = runComposeUiTest {
        showDesktop()
        focusField()
        val suggestionBefore = backgroundOf(suggestion)
        val newStudentRowBefore = backgroundOf(newStudentRow)

        field().performKeyInput { pressKey(Key.Tab) }
        waitForIdle()

        onNode(suggestion).assertIsFocused()
        assertNotEquals(suggestionBefore, backgroundOf(suggestion))
        assertEquals(newStudentRowBefore, backgroundOf(newStudentRow))
    }

    @Test
    fun `shift tab from the clicked field marks the button before it`() = runComposeUiTest {
        val button = hasText("Before")
        show {
            Column {
                TextButton(onClick = {}, modifier = Modifier.fillMaxWidth()) { Text("Before") }
                QuickAddSection(uiState = it, onCommand = ::onCommand, isDesktop = true)
            }
        }
        focusField()
        val buttonBefore = backgroundOf(button)

        field().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
        waitForIdle()

        onNode(button).assertIsFocused()
        assertNotEquals(buttonBefore, backgroundOf(button))
    }

    @Test
    fun `a mouse click on a suggestion leaves the focus in the field`() = runComposeUiTest {
        showDesktop()
        focusField()

        onNode(suggestion).performMouseInput { click() }
        waitForIdle()

        assertEquals(1, adds.size)
        field().assertIsFocused()
    }

    @Test
    fun `a mouse click on the new student row leaves the focus in the field`() = runComposeUiTest {
        showDesktop()
        focusField()

        onNode(newStudentRow).performMouseInput { click() }
        waitForIdle()

        assertEquals(listOf<ClassCommand>(ClassCommand.QuickAddNew), adds)
        field().assertIsFocused()
    }

    @Test
    fun `a tap on a suggestion in the phone card leaves the focus in the field`() = runComposeUiTest {
        showPhone()
        focusField()

        onNode(suggestion).performTouchInput { click() }
        waitForIdle()

        assertEquals(1, adds.size)
        field().assertIsFocused()
    }

    @Test
    fun `a tap while the field has no focus does not give it any, so no keyboard opens`() = runComposeUiTest {
        showPhone()

        onNode(suggestion).performTouchInput { click() }
        waitForIdle()

        assertEquals(1, adds.size)
        field().assertIsNotFocused()
    }

    @Test
    fun `a tap on the new student row while the field has no focus does not give it any`() = runComposeUiTest {
        showPhone()

        onNode(newStudentRow).performTouchInput { click() }
        waitForIdle()

        assertEquals(listOf<ClassCommand>(ClassCommand.QuickAddNew), adds)
        field().assertIsNotFocused()
    }

    @Test
    fun `a mouse click on the suggestion that has the focus returns it to the field`() = runComposeUiTest {
        showDesktop()
        tabToSuggestion()

        onNode(suggestion).performMouseInput { click() }
        waitForIdle()

        assertEquals(1, adds.size)
        field().assertIsFocused()
    }

    @Test
    fun `a press dragged off the suggestion that has the focus adds nothing and leaves it there`() = runComposeUiTest {
        showDesktop()
        tabToSuggestion()

        onNode(suggestion).performMouseInput {
            moveTo(center)
            press()
            moveTo(bottomCenter + Offset(0f, height * 4f))
            release()
        }
        waitForIdle()

        assertEquals(emptyList<ClassCommand>(), adds)
        onNode(suggestion).assertIsFocused()
    }

    @Test
    fun `tab still reaches a suggestion and enter on it returns the focus to the field`() = runComposeUiTest {
        showPhone()
        tabToSuggestion()

        onNode(suggestion).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()

        assertEquals(1, adds.size)
        field().assertIsFocused()
    }

    @Test
    fun `space on the new student row returns the focus to the field`() = runComposeUiTest {
        showDesktop()
        focusField()
        val tabsToNewStudentRow = typed.quickAdd.suggestions.size + 1
        field().performKeyInput { pressKey(Key.Tab) }
        repeat(tabsToNewStudentRow - 1) { index ->
            onNode(hasText(typed.quickAdd.suggestions[index].name)).performKeyInput { pressKey(Key.Tab) }
        }
        onNode(newStudentRow).assertIsFocused()

        onNode(newStudentRow).performKeyInput { pressKey(Key.Spacebar) }
        waitForIdle()

        assertEquals(listOf<ClassCommand>(ClassCommand.QuickAddNew), adds)
        field().assertIsFocused()
    }
}
