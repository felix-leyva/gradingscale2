package de.felixlf.gradingscale2.features.classes.detail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_add_students_cd
import de.felixlf.gradingscale2.core.ui.resources.classes_back_cd
import de.felixlf.gradingscale2.core.ui.resources.classes_quick_add_cd
import de.felixlf.gradingscale2.core.ui.resources.classes_suggestions_cd
import de.felixlf.gradingscale2.entities.features.classes.detail.ClassCommand
import de.felixlf.gradingscale2.features.classes.components.ClassesPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource
import kotlin.test.Test
import kotlin.test.assertTrue

private val PHONE_WIDTH = 360.dp

/** What the keyboard leaves of a phone screen. */
private val HEIGHT_ABOVE_KEYBOARD = 460.dp

@OptIn(ExperimentalTestApi::class)
class QuickAddGroupTest {
    private val withSuggestions = ClassesPreviewData.quickAddSo
    private var uiState by mutableStateOf(withSuggestions.copy(quickAdd = ClassesPreviewData.classNineB.quickAdd))
    private lateinit var fieldLabel: String
    private lateinit var suggestionsLabel: String
    private lateinit var footerLabel: String
    private lateinit var backLabel: String

    private fun ComposeUiTest.showClass() = setContent {
        fieldLabel = stringResource(Res.string.classes_quick_add_cd, uiState.name)
        suggestionsLabel = stringResource(Res.string.classes_suggestions_cd)
        footerLabel = stringResource(Res.string.classes_add_students_cd, uiState.name)
        backLabel = stringResource(Res.string.classes_back_cd)
        AppTheme {
            Box(modifier = Modifier.size(PHONE_WIDTH, HEIGHT_ABOVE_KEYBOARD)) {
                ClassPhoneContent(
                    uiState = uiState,
                    onCommand = { if (it is ClassCommand.QuickAddQueryChanged) uiState = withSuggestions },
                    onBack = {},
                    onMoreActions = {},
                    onOpenStudent = {},
                    onOpenEvaluation = {},
                )
            }
        }
    }

    @Test
    fun `typing scrolls the suggestions between the header and the footer`() = runComposeUiTest {
        showClass()
        waitForIdle()
        val isField: SemanticsMatcher = hasSetTextAction() and hasContentDescription(fieldLabel)
        onNode(hasScrollToIndexAction()).performScrollToNode(isField)
        onNode(isField).performClick()

        onNode(isField).performTextInput(withSuggestions.quickAdd.query)
        waitForIdle()

        val suggestions = onNodeWithContentDescription(suggestionsLabel).getUnclippedBoundsInRoot()
        val footer = onNodeWithContentDescription(footerLabel).getUnclippedBoundsInRoot()
        val header = onNodeWithContentDescription(backLabel).getUnclippedBoundsInRoot()
        val field = onNode(isField).getUnclippedBoundsInRoot()
        assertTrue(suggestions.bottom <= footer.top, "suggestions end at ${suggestions.bottom}, footer starts at ${footer.top}")
        assertTrue(field.top >= header.bottom, "field starts at ${field.top}, header ends at ${header.bottom}")
    }
}
