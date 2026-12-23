package de.felixlf.gradingscale2.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.classes.api.NewClassWindowEntry
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListRoute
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
 * always closes its own route.
 */

@Composable
internal fun EvaluationListNavEntry(route: EvaluationListRoute, appNavController: AppNavController) {
    val entry = koinInject<EvaluationListScreenEntry>()
    val newClassWindow = koinInject<NewClassWindowEntry>()
    PersistentScaffold(snackbarHost = {}) {
        entry(
            route.rubricId,
            Modifier.padding(it),
            { appNavController.close(route) },
            { evaluationId -> appNavController.open(EvaluationRoute(evaluationId)) },
            { evaluationId, studentId -> appNavController.open(GradeStudentRoute(evaluationId, studentId)) },
            { onCreated, onDismiss -> newClassWindow(onCreated, onDismiss) },
        )
    }
}

@Composable
internal fun EvaluationNavEntry(route: EvaluationRoute, appNavController: AppNavController) {
    val entry = koinInject<EvaluationScreenEntry>()
    PersistentScaffold(snackbarHost = {}) {
        entry(
            route.evaluationId,
            Modifier.padding(it),
            { appNavController.close(route) },
            { evaluationId, studentId -> appNavController.open(GradeStudentRoute(evaluationId, studentId)) },
            { classId -> appNavController.open(ClassRoute(classId)) },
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
