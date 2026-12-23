package de.felixlf.gradingscale2.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import de.felixlf.gradingscale2.feature.calculator.api.CalculatorScreenEntry
import de.felixlf.gradingscale2.feature.classes.api.AllStudentsRoute
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.gradescales.api.GradeScalesScreenEntry
import de.felixlf.gradingscale2.feature.importer.api.ImporterScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListRoute
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import de.felixlf.gradingscale2.feature.rubric.api.RubricListScreenEntry
import de.felixlf.gradingscale2.feature.weightedcalculator.api.WeightedCalculatorScreenEntry
import de.felixlf.gradingscale2.scaffold.EditingScaffold
import de.felixlf.gradingscale2.scaffold.PersistentScaffold
import org.koin.compose.koinInject

/** The screen of every tab and route, the same for all stacks. */
internal fun navEntryProvider(appNavController: AppNavController): (NavKey) -> NavEntry<NavKey> = entryProvider {
    entry<Destinations> { destination -> DestinationNavEntry(destination, appNavController) }
    entry<CreateRubricRoute> { CreateRubricNavEntry(appNavController) }
    entry<EditRubricRoute> { route -> EditRubricNavEntry(route, appNavController) }
    entry<EvaluationListRoute> { route -> EvaluationListNavEntry(route, appNavController) }
    entry<EvaluationRoute> { route -> WithBackTarget(route, appNavController) { EvaluationNavEntry(route, appNavController) } }
    entry<GradeStudentRoute> { route -> WithBackTarget(route, appNavController) { GradeStudentNavEntry(route, appNavController) } }
    entry<ClassRoute> { route -> WithBackTarget(route, appNavController) { ClassNavEntry(route, appNavController) } }
    entry<AllStudentsRoute> { AllStudentsNavEntry(appNavController) }
}

@Composable
private fun DestinationNavEntry(destination: Destinations, appNavController: AppNavController) {
    when (destination) {
        Destinations.GradeScaleList -> {
            val gradeScalesEntry = koinInject<GradeScalesScreenEntry>()
            PersistentScaffold { gradeScalesEntry(Modifier.padding(it)) }
        }

        Destinations.GradeScaleCalculator -> {
            val calculatorEntry = koinInject<CalculatorScreenEntry>()
            PersistentScaffold { calculatorEntry(Modifier.padding(it)) }
        }

        Destinations.WeightedGradeCalculator -> {
            val weightedCalculatorEntry = koinInject<WeightedCalculatorScreenEntry>()
            PersistentScaffold { weightedCalculatorEntry(Modifier.padding(it)) }
        }

        Destinations.GradeImporter -> {
            val importerEntry = koinInject<ImporterScreenEntry>()
            PersistentScaffold { importerEntry(Modifier.padding(it)) }
        }

        Destinations.Rubrics -> RubricsNavEntry(appNavController)

        Destinations.Classes -> ClassesNavEntry(appNavController)
    }
}

@Composable
private fun RubricsNavEntry(appNavController: AppNavController) {
    val rubricListEntry = koinInject<RubricListScreenEntry>()
    val onCreateRubric = dropUnlessResumed { appNavController.open(CreateRubricRoute) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val onOpenRubric: (String) -> Unit = { rubricId ->
        // Same guard as dropUnlessResumed, which only wraps parameterless callbacks.
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            appNavController.open(EditRubricRoute(rubricId))
        }
    }
    PersistentScaffold { rubricListEntry(Modifier.padding(it), onCreateRubric, onOpenRubric) }
}

@Composable
private fun CreateRubricNavEntry(appNavController: AppNavController) {
    val createRubricEntry = koinInject<CreateRubricScreenEntry>()
    EditingScaffold {
        createRubricEntry(
            Modifier.padding(it),
            { appNavController.close(CreateRubricRoute) },
            { rubricId -> appNavController.replace(CreateRubricRoute, EditRubricRoute(rubricId)) },
        )
    }
}

/**
 * The editor renders the app's single snackbar host inside its own Scaffold (above its footer), so this entry shows
 * none. onOpenRubric and onUseForEvaluation answer async UIModel events (Duplicate finished, flush before opening the
 * evaluations), not taps: no resumed guard.
 */
@Composable
private fun EditRubricNavEntry(route: EditRubricRoute, appNavController: AppNavController) {
    val editRubricEntry = koinInject<EditRubricScreenEntry>()
    EditingScaffold(snackbarHost = {}) {
        editRubricEntry(
            route.rubricId,
            Modifier.padding(it),
            { appNavController.close(route) },
            { rubricId -> appNavController.replace(route, EditRubricRoute(rubricId)) },
            { rubricId -> appNavController.open(EvaluationListRoute(rubricId)) },
        )
    }
}
