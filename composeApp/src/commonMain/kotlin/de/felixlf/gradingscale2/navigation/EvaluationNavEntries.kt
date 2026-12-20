package de.felixlf.gradingscale2.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentScreenEntry
import de.felixlf.gradingscale2.scaffold.PersistentScaffold
import org.koin.compose.koinInject

/*
 * The evaluation entries (#21), out of MainNavHost to keep it near the ~140-line target. The callbacks are plain push
 * calls: onOpenEvaluation also answers the async Created event, which a resumed guard could drop, so the screens guard
 * their taps themselves. List and evaluation render the app's single snackbar host in their own Scaffold (above the FAB
 * and the phone footer), so their entries show none; the grading placeholder has neither and keeps the default host.
 */

@Composable
internal fun EvaluationListNavEntry(route: EvaluationListRoute, appNavController: AppNavController) {
    val entry = koinInject<EvaluationListScreenEntry>()
    PersistentScaffold(snackbarHost = {}) {
        entry(
            route.rubricId,
            Modifier.padding(it),
            appNavController::pop,
            { evaluationId -> appNavController.push(EvaluationRoute(evaluationId)) },
            { evaluationId, studentId -> appNavController.push(GradeStudentRoute(evaluationId, studentId)) },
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
            appNavController::pop,
            { evaluationId, studentId -> appNavController.push(GradeStudentRoute(evaluationId, studentId)) },
        )
    }
}

@Composable
internal fun GradeStudentNavEntry(route: GradeStudentRoute, appNavController: AppNavController) {
    val entry = koinInject<GradeStudentScreenEntry>()
    PersistentScaffold {
        entry(route.evaluationId, route.studentId, Modifier.padding(it), appNavController::pop)
    }
}
