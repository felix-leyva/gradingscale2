package de.felixlf.gradingscale2.features.rubric.editor

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.felixlf.gradingscale2.features.rubric.evaluations.FakeNewEvaluationUIModel
import de.felixlf.gradingscale2.features.rubric.evaluations.NewEvaluationViewModel
import de.felixlf.gradingscale2.theme.AppTheme
import org.koin.compose.KoinIsolatedContext
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/** The real editor screen over [model], in the layout of the window. */
@Composable
internal fun DeleteRubricTestScreen(
    model: FakeEditRubricUIModel,
    darkTheme: Boolean = false,
    onBack: () -> Unit = {},
    shareWindow: (@Composable (rubricId: String, onDismiss: () -> Unit) -> Unit)? = null,
) = KoinIsolatedContext(remember { koinApplication { modules(module { single { SnackbarHostState() } }) } }) {
    AppTheme(darkTheme = darkTheme) {
        EditRubricScreen(
            rubricId = "oral-exam",
            onBack = onBack,
            onOpenRubric = {},
            onStartGrading = { _, _ -> },
            newClassWindow = { _, _ -> },
            shareWindow = shareWindow,
            viewModel = remember { EditRubricViewModel(model) },
            newEvaluationViewModel = remember { NewEvaluationViewModel(FakeNewEvaluationUIModel()) },
        )
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.openMoreMenu(name: String = "More options") {
    onNodeWithContentDescription(name).performClick()
    waitForIdle()
}

/** The menu row has the text of the button in the window, so this expects the menu to be the only place with it. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.tapDeleteRubric(name: String = "Delete rubric") {
    onNodeWithText(name).performClick()
    waitForIdle()
}
