package de.felixlf.gradingscale2.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import de.felixlf.gradingscale2.feature.calculator.api.CalculatorScreenEntry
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
import de.felixlf.gradingscale2.scaffold.PersistentScaffold
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import org.koin.compose.koinInject

/**
 * Serialization setup used to persist the back stack. Non-JVM targets (iOS, wasm) have no reflection, so every
 * [NavKey] implementation must be registered explicitly.
 */
internal val navSavedStateConfiguration = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(Destinations::class)
            subclass(CreateRubricRoute::class)
            subclass(EditRubricRoute::class)
            subclass(EvaluationListRoute::class)
            subclass(EvaluationRoute::class)
            subclass(GradeStudentRoute::class)
        }
    }
}

@Composable
fun MainNavHost(
    modifier: Modifier = Modifier,
    appNavController: AppNavController,
) {
    NavDisplay(
        backStack = appNavController.backStack,
        modifier = modifier,
        onBack = appNavController::pop,
        // No animations (AGENTS.md: desktop drag-resize freeze); this ticket adds the first push / pop / replace.
        transitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
        popTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
        predictivePopTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<Destinations> { destination ->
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

                    Destinations.Rubrics -> {
                        val rubricListEntry = koinInject<RubricListScreenEntry>()
                        val onCreateRubric = dropUnlessResumed { appNavController.push(CreateRubricRoute) }
                        val lifecycleOwner = LocalLifecycleOwner.current
                        val onOpenRubric: (String) -> Unit = { rubricId ->
                            // Same guard as dropUnlessResumed, which only wraps parameterless callbacks.
                            if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                                appNavController.push(EditRubricRoute(rubricId))
                            }
                        }
                        PersistentScaffold {
                            rubricListEntry(Modifier.padding(it), onCreateRubric, onOpenRubric)
                        }
                    }
                }
            }
            entry<CreateRubricRoute> {
                val createRubricEntry = koinInject<CreateRubricScreenEntry>()
                PersistentScaffold {
                    createRubricEntry(
                        Modifier.padding(it),
                        appNavController::pop,
                        { rubricId -> appNavController.replaceTop(EditRubricRoute(rubricId)) },
                    )
                }
            }
            entry<EditRubricRoute> { route ->
                val editRubricEntry = koinInject<EditRubricScreenEntry>()
                // The editor renders the app's single snackbar host inside its own Scaffold (above its footer), so this
                // entry shows none. onOpenRubric and onUseForEvaluation answer async UIModel events (Duplicate finished,
                // flush before opening the evaluations), not taps: no resumed guard, like onRubricSaved above.
                PersistentScaffold(snackbarHost = {}) {
                    editRubricEntry(
                        route.rubricId,
                        Modifier.padding(it),
                        appNavController::pop,
                        { rubricId -> appNavController.replaceTop(EditRubricRoute(rubricId)) },
                        { rubricId -> appNavController.push(EvaluationListRoute(rubricId)) },
                    )
                }
            }
            entry<EvaluationListRoute> { route -> EvaluationListNavEntry(route, appNavController) }
            entry<EvaluationRoute> { route -> EvaluationNavEntry(route, appNavController) }
            entry<GradeStudentRoute> { route -> GradeStudentNavEntry(route, appNavController) }
        },
    )
}
