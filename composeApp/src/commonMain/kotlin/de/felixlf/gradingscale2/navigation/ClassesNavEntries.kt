package de.felixlf.gradingscale2.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.feature.classes.api.AllStudentsRoute
import de.felixlf.gradingscale2.feature.classes.api.AllStudentsScreenEntry
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.classes.api.ClassScreenEntry
import de.felixlf.gradingscale2.feature.classes.api.ClassesScreenEntry
import de.felixlf.gradingscale2.feature.export.api.ClassExportWindowEntry
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.scaffold.EditingScaffold
import de.felixlf.gradingscale2.scaffold.PersistentScaffold
import org.koin.compose.koinInject

/*
 * The Classes entries (#46), out of MainNavHost to keep it near the ~140-line target. The callbacks only check that
 * their screen is still on top ([whileOnTop]): onOpenClass also answers the async ClassCreated event, which a resumed guard
 * could drop, so the screens guard their taps themselves. onBack answers Archive / Delete too, so a screen always closes
 * its own route. Each screen renders the app's single snackbar host in its own layout (above its footer, or bottom-start
 * on the desktop), so the entries show none.
 */

@Composable
internal fun ClassesNavEntry(appNavController: AppNavController) {
    val entry = koinInject<ClassesScreenEntry>()
    val exportWindow = koinInject<ClassExportWindowEntry>()
    PersistentScaffold(snackbarHost = {}) {
        entry(
            Modifier.padding(it),
            { classId -> appNavController.whileOnTop(RubricPart.Classes) { open(ClassRoute(classId)) } },
            { appNavController.whileOnTop(RubricPart.Classes) { open(AllStudentsRoute) } },
            { evaluationId -> appNavController.whileOnTop(RubricPart.Classes) { open(EvaluationRoute(evaluationId)) } },
            { classId, onDismiss -> exportWindow(classId, onDismiss) },
        )
    }
}

@Composable
internal fun ClassNavEntry(route: ClassRoute, appNavController: AppNavController) {
    val entry = koinInject<ClassScreenEntry>()
    val exportWindow = koinInject<ClassExportWindowEntry>()
    EditingScaffold {
        entry(
            route.classId,
            Modifier.padding(it),
            { appNavController.close(route) },
            // OQ-13 A: a copy replaces the class route, so Back returns to the list, not to the source class.
            { classId -> appNavController.replace(route, ClassRoute(classId)) },
            { evaluationId -> appNavController.whileOnTop(route) { open(EvaluationRoute(evaluationId)) } },
            { classId, onDismiss -> exportWindow(classId, onDismiss) },
        )
    }
}

@Composable
internal fun AllStudentsNavEntry(appNavController: AppNavController) {
    val entry = koinInject<AllStudentsScreenEntry>()
    PersistentScaffold(snackbarHost = {}) {
        entry(Modifier.padding(it)) { appNavController.close(AllStudentsRoute) }
    }
}
