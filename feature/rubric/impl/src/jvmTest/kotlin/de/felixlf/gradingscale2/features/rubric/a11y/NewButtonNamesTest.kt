package de.felixlf.gradingscale2.features.rubric.a11y

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.v2.runComposeUiTest
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluations_new
import de.felixlf.gradingscale2.core.ui.resources.rubric_list_new
import de.felixlf.gradingscale2.entities.features.rubric.evaluations.EvaluationListUIState
import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListUIState
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationListCallbacks
import de.felixlf.gradingscale2.features.rubric.evaluations.EvaluationListContent
import de.felixlf.gradingscale2.features.rubric.list.RubricListContent
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.test.Test

/** M3's extended button hides its text from screen readers, so each one has to name itself. */
@OptIn(ExperimentalTestApi::class)
class NewButtonNamesTest {
    @Test
    fun `New rubric has a name`() = assertButtonIsNamed(Res.string.rubric_list_new) {
        RubricListContent(uiState = RubricListUIState.Loading, layout = AdaptiveLayout.Phone, onCreateRubric = {}, onOpenRubric = {})
    }

    @Test
    fun `New evaluation has a name`() = assertButtonIsNamed(Res.string.rubric_evaluations_new) {
        EvaluationListContent(
            uiState = EvaluationListUIState(isLoading = false, hasUsableRubric = true),
            isRubricOpen = false,
            layout = AdaptiveLayout.Phone,
            snackbarHostState = remember { SnackbarHostState() },
            callbacks = EvaluationListCallbacks(),
        )
    }

    private fun assertButtonIsNamed(name: StringResource, content: @Composable () -> Unit) = runComposeUiTest {
        lateinit var label: String
        setContent {
            label = stringResource(name)
            AppTheme { content() }
        }
        waitForIdle()

        onNodeWithContentDescription(label).assertHasClickAction()
    }
}
