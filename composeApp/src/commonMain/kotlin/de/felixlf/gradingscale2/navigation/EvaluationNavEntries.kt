package de.felixlf.gradingscale2.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.feature.classes.api.EditClassWindowEntry
import de.felixlf.gradingscale2.feature.classes.api.NewClassWindowEntry
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentScreenEntry
import de.felixlf.gradingscale2.scaffold.PersistentScaffold
import org.koin.compose.koinInject

/*
 * The evaluation entries (#21), out of MainNavHost to keep it near the ~140-line target. The callbacks are plain open
 * calls: onOpenEvaluation also answers the async Created event, which a resumed guard could drop, so the screens guard
 * their taps themselves. All three screens render the app's single snackbar host in their own Scaffold (above the FAB,
 * the phone footer and the grading result bar), so their entries show none. onBack also answers "deleted", so a screen
 * always closes its own route. The windows of the classes feature come in here, so that the two features do not depend on
 * each other.
 */

@Composable
internal fun EvaluationListNavEntry(appNavController: AppNavController) {
    val entry = koinInject<EvaluationListScreenEntry>()
    val newClassWindow = koinInject<NewClassWindowEntry>()
    PersistentScaffold(snackbarHost = {}) {
        entry(
            Modifier.padding(it),
            { evaluationId -> appNavController.open(EvaluationRoute(evaluationId)) },
            appNavController::openGrading,
            appNavController.state.rubrics.isNotEmpty(),
            // Shows what is open in Rubrics instead of a second wizard: open() never closes something there.
            { appNavController.open(CreateRubricRoute) },
            { onCreated, onDismiss -> newClassWindow(onCreated, onDismiss) },
        )
    }
}

@Composable
internal fun EvaluationNavEntry(route: EvaluationRoute, appNavController: AppNavController) {
    val entry = koinInject<EvaluationScreenEntry>()
    val editClassWindow = koinInject<EditClassWindowEntry>()
    PersistentScaffold(snackbarHost = {}) {
        entry(
            route.evaluationId,
            Modifier.padding(it),
            { appNavController.close(route) },
            appNavController::openGrading,
            { classId, onDismiss -> editClassWindow(classId, onDismiss) },
        )
    }
}

@Composable
internal fun GradeStudentNavEntry(route: GradeStudentRoute, appNavController: AppNavController) {
    val entry = koinInject<GradeStudentScreenEntry>()
    PersistentScaffold(snackbarHost = {}) {
        entry(route.evaluationId, route.studentId, Modifier.padding(it)) { appNavController.close(route) }
    }
}
