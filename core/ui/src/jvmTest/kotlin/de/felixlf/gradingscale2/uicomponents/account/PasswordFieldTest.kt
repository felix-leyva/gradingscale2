package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PasswordFieldTest {
    @Test
    fun typedPassword_isNotPublishedToAccessibility() = runComposeUiTest {
        val state = TextFieldState()
        setContent { AppTheme(darkTheme = false) { Field(state) } }

        onNodeWithContentDescription("Password").performTextInput("secret 1")

        val field = onNode(hasSetTextAction(), useUnmergedTree = true).fetchSemanticsNode()
        assertEquals("\u2022".repeat(8), field.editableText())
        assertEquals("secret 1", state.text.toString())
    }

    /** One mask per UTF-16 unit, not per character, or the selection would point past the end of the text. */
    @Test
    fun mask_keepsTheLengthOfTheText() = runComposeUiTest {
        val state = TextFieldState("a\uD83D\uDD11b")
        setContent { AppTheme(darkTheme = false) { Field(state) } }

        val field = onNode(hasSetTextAction(), useUnmergedTree = true).fetchSemanticsNode()

        assertEquals("\u2022".repeat(state.text.length), field.editableText())
    }

    /**
     * Password managers learn of changes from here, so it must stay the real text. The value they read first is
     * Android-only and not covered.
     */
    @Test
    fun typedPassword_staysReadableForAutofill() = runComposeUiTest {
        setContent { AppTheme(darkTheme = false) { Field(TextFieldState("secret 1")) } }

        val field = onNodeWithContentDescription("Password").fetchSemanticsNode()

        assertEquals("secret 1", field.config.getOrNull(SemanticsProperties.InputText)?.text)
    }

    @Composable
    private fun Field(state: TextFieldState) =
        PasswordField(state = state, isNewPassword = false, enabled = true, errorText = null, onDone = {})

    private fun SemanticsNode.editableText(): String? = config.getOrNull(SemanticsProperties.EditableText)?.text
}
