package de.felixlf.gradingscale2.uicomponents.account

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val ERROR = "The password is not correct."
private const val RULE = "At least 8 characters"

/** What Compose hands to a screen reader; whether TalkBack speaks it, only a device shows. */
@OptIn(ExperimentalTestApi::class)
class FieldErrorTest {
    private var errorText by mutableStateOf<String?>(null)
    private val isLive = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)

    private fun forEveryField(test: ComposeUiTest.() -> Unit) = listOf<@Composable () -> Unit>(
        { EmailField(value = "", onValueChange = {}, enabled = true, errorText = errorText) },
        { PasswordField(TextFieldState(), isNewPassword = false, enabled = true, errorText = errorText, onDone = {}) },
        { PasswordField(TextFieldState(), isNewPassword = true, enabled = true, errorText = errorText, onDone = {}) },
    ).forEach { field ->
        errorText = null
        runComposeUiTest {
            setContent { AppTheme(darkTheme = false) { field() } }
            test()
        }
    }

    /** Inside the field it would be silent: Compose reports a change there as one of the field, which is not live. */
    @Test
    fun anError_isALiveRegionBesideTheField_onlyWhileItIsThere() = forEveryField {
        onAllNodes(isLive, useUnmergedTree = true).assertCountEquals(0)

        errorText = ERROR
        waitForIdle()
        val announcement = onNode(isLive, useUnmergedTree = true)
        announcement.assert(hasText(ERROR)).assert(!hasAnyAncestor(hasSetTextAction()))
        assertTrue(announcement.fetchSemanticsNode().boundsInRoot.height > 0, "TalkBack skips a node without a size")

        errorText = null
        waitForIdle()
        onAllNodes(isLive, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun theField_saysItsErrorOnce() = forEveryField {
        errorText = ERROR
        waitForIdle()

        val field = onNode(hasSetTextAction()).assert(!hasText(ERROR)).fetchSemanticsNode()
        assertEquals(ERROR, field.config.getOrNull(SemanticsProperties.Error))
    }

    @Test
    fun theRuleForANewPassword_staysPartOfTheField() = runComposeUiTest {
        setContent {
            AppTheme(darkTheme = false) {
                PasswordField(TextFieldState(), isNewPassword = true, enabled = true, errorText = null, onDone = {})
            }
        }

        onNode(hasSetTextAction()).assert(hasText(RULE, substring = true))
    }
}
