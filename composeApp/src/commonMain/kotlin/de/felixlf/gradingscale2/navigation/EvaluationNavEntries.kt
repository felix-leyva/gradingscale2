package de.felixlf.gradingscale2.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.feature.classes.api.EditClassWindowEntry
import de.felixlf.gradingscale2.feature.classes.api.NewClassWindowEntry
import de.felixlf.gradingscale2.feature.export.api.EvaluationExportWindowEntry
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentScreenEntry
import de.felixlf.gradingscale2.scaffold.PersistentScaffold
import org.koin.compose.koinInject

/*
 * The evaluation entries (#21), out of MainNavHost to keep it near the ~140-line target. The callbacks only check
 * that their screen is still on top ([whileOnTop]): onOpenEvaluation also answers the async Created event, which a resumed
 * guard could drop, so the screens guard their taps themselves. All three screens render the app's single snackbar host in
 * their own Scaffold (above the FAB, the phone footer and the grading result bar), so their entries show none. onBack also
 * answers "deleted", so a screen always closes its own route. The windows of the classes and the export feature come in here, so that
 * the features do not depend on each other.
 */

@Composable
internal fun EvaluationListNavEntry(appNavController: AppNavController) {
    val entry = koinInject<EvaluationListScreenEntry>()
    val newClassWindow = koinInject<NewClassWindowEntry>()
    PersistentScaffold(snackbarHost = {}) {
        entry(
            Modifier.padding(it),
            { evaluationId -> appNavController.whileOnTop(RubricPart.Evaluations) { open(EvaluationRoute(evaluationId)) } },
            { evaluationId, studentId ->
                appNavController.whileOnTop(RubricPart.Evaluations) { openGrading(evaluationId, studentId) }
            },
            appNavController.state.rubrics.isNotEmpty(),
            // Shows what is open in Rubrics instead of a second wizard: open() never closes something there.
            { appNavController.whileOnTop(RubricPart.Evaluations) { open(CreateRubricRoute) } },
            { onCreated, onDismiss -> newClassWindow(onCreated, onDismiss) },
        )
    }
}

@Composable
internal fun EvaluationNavEntry(route: EvaluationRoute, appNavController: AppNavController) {
    val entry = koinInject<EvaluationScreenEntry>()
    val editClassWindow = koinInject<EditClassWindowEntry>()
    val exportWindow = koinInject<EvaluationExportWindowEntry>()
    PersistentScaffold(snackbarHost = {}) {
        entry(
            route.evaluationId,
            Modifier.padding(it),
            { appNavController.close(route) },
            { evaluationId, studentId -> appNavController.whileOnTop(route) { openGrading(evaluationId, studentId) } },
            { classId, onDismiss -> editClassWindow(classId, onDismiss) },
            { evaluationId, onDismiss -> exportWindow(evaluationId, onDismiss) },
        )
    }
}

@Composable
internal fun GradeStudentNavEntry(route: GradeStudentRoute, appNavController: AppNavController) {
    val entry = koinInject<GradeStudentScreenEntry>()
    val exportWindow = koinInject<EvaluationExportWindowEntry>()
    PersistentScaffold(snackbarHost = {}) {
        entry(
            route.evaluationId,
            route.studentId,
            Modifier.padding(it),
            { appNavController.close(route) },
            { evaluationId, onDismiss -> exportWindow(evaluationId, onDismiss) },
        )
    }
}
