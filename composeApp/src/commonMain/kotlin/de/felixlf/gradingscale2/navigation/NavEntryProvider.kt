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
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.feature.calculator.api.CalculatorScreenEntry
import de.felixlf.gradingscale2.feature.classes.api.AllStudentsRoute
import de.felixlf.gradingscale2.feature.classes.api.ClassRoute
import de.felixlf.gradingscale2.feature.classes.api.NewClassWindowEntry
import de.felixlf.gradingscale2.feature.gradescales.api.GradeScalesScreenEntry
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import de.felixlf.gradingscale2.feature.importer.api.ImporterScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricRoute
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationRoute
import de.felixlf.gradingscale2.feature.rubric.api.GradeStudentRoute
import de.felixlf.gradingscale2.feature.rubric.api.RubricListScreenEntry
import de.felixlf.gradingscale2.feature.sharing.api.ShareTarget
import de.felixlf.gradingscale2.feature.weightedcalculator.api.WeightedCalculatorScreenEntry
import de.felixlf.gradingscale2.scaffold.EditingScaffold
import de.felixlf.gradingscale2.scaffold.PersistentScaffold
import de.felixlf.gradingscale2.scaffold.currentNavigationLayout
import de.felixlf.gradingscale2.scaffold.settingsOfScreens
import org.koin.compose.koinInject

/** The screen of every tab, part and route, the same for all stacks. */
internal fun navEntryProvider(
    appNavController: AppNavController,
    importedCopies: ImportedCopies,
    onOpenSettings: () -> Unit,
): (NavKey) -> NavEntry<NavKey> = entryProvider {
    entry<Destinations> { destination -> DestinationNavEntry(destination, appNavController, importedCopies, onOpenSettings) }
    entry<RubricPart> { part -> RubricPartNavEntry(part, appNavController) }
    entry<CreateRubricRoute> { CreateRubricNavEntry(appNavController) }
    entry<EditRubricRoute> { route -> EditRubricNavEntry(route, appNavController) }
    entry<EvaluationRoute> { route -> EvaluationNavEntry(route, appNavController) }
    entry<GradeStudentRoute> { route -> GradeStudentNavEntry(route, appNavController) }
    entry<ClassRoute> { route -> ClassNavEntry(route, appNavController) }
    entry<AllStudentsRoute> { AllStudentsNavEntry(appNavController) }
}

@Composable
private fun DestinationNavEntry(
    destination: Destinations,
    appNavController: AppNavController,
    importedCopies: ImportedCopies,
    onOpenSettings: () -> Unit,
) {
    val openSettingsOnScreen = settingsOfScreens(currentNavigationLayout(), onOpenSettings)
    when (destination) {
        Destinations.GradeScaleList -> {
            val gradeScalesEntry = koinInject<GradeScalesScreenEntry>()
            val shareWindow = shareWindowFor(ShareTarget::GradeScale)
            PersistentScaffold {
                gradeScalesEntry(
                    Modifier.padding(it),
                    shareWindow,
                    importedCopies.scaleToShow,
                    importedCopies::onScaleShown,
                    openSettingsOnScreen,
                )
            }
        }

        Destinations.GradeScaleCalculator -> {
            val calculatorEntry = koinInject<CalculatorScreenEntry>()
            PersistentScaffold { calculatorEntry(Modifier.padding(it), openSettingsOnScreen) }
        }

        Destinations.WeightedGradeCalculator -> {
            val weightedCalculatorEntry = koinInject<WeightedCalculatorScreenEntry>()
            PersistentScaffold { weightedCalculatorEntry(Modifier.padding(it), openSettingsOnScreen) }
        }

        Destinations.GradeImporter -> {
            val importerEntry = koinInject<ImporterScreenEntry>()
            val moderation = moderationSlotsFor()
            val rulesWindow = rulesWindowFor()
            PersistentScaffold {
                importerEntry(
                    Modifier.padding(it),
                    appNavController.state.importPlace,
                    appNavController::changeImport,
                    importedCopies::onImported,
                    importedCopies::onOpenCopy,
                    moderation,
                    rulesWindow,
                )
            }
        }

        // MainNavHost shows the lit part instead. Not an empty screen: that would hide the mistake.
        Destinations.RubricsAndClasses -> error("Rubrics & Classes has no screen of its own")
    }
}

@Composable
private fun RubricPartNavEntry(part: RubricPart, appNavController: AppNavController) = when (part) {
    RubricPart.Evaluations -> EvaluationListNavEntry(appNavController)
    RubricPart.Rubrics -> RubricsNavEntry(appNavController)
    RubricPart.Classes -> ClassesNavEntry(appNavController)
}

@Composable
private fun RubricsNavEntry(appNavController: AppNavController) {
    val rubricListEntry = koinInject<RubricListScreenEntry>()
    val onCreateRubric = dropUnlessResumed { appNavController.whileOnTop(RubricPart.Rubrics) { open(CreateRubricRoute) } }
    val lifecycleOwner = LocalLifecycleOwner.current
    val onOpenRubric: (String) -> Unit = { rubricId ->
        // Same guard as dropUnlessResumed, which only wraps parameterless callbacks.
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            appNavController.whileOnTop(RubricPart.Rubrics) { open(EditRubricRoute(rubricId)) }
        }
    }
    val onFindShared = dropUnlessResumed {
        appNavController.whileOnTop(RubricPart.Rubrics) { openImport(ImportPart.Rubrics) }
    }
    val isSharingAvailable = koinInject<SharingAvailability>().isAvailable
    PersistentScaffold {
        rubricListEntry(Modifier.padding(it), onCreateRubric, onOpenRubric, onFindShared.takeIf { isSharingAvailable })
    }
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
 * onOpenRubric and onStartGrading answer async UIModel events (Duplicate finished, the new evaluation is stored),
 * not taps: no resumed guard. A class without students has nobody to grade, so its evaluation opens instead.
 */
@Composable
private fun EditRubricNavEntry(route: EditRubricRoute, appNavController: AppNavController) {
    val editRubricEntry = koinInject<EditRubricScreenEntry>()
    val newClassWindow = koinInject<NewClassWindowEntry>()
    val shareWindow = shareWindowFor(ShareTarget::Rubric)
    EditingScaffold {
        editRubricEntry(
            route.rubricId,
            Modifier.padding(it),
            { appNavController.close(route) },
            { rubricId -> appNavController.replace(route, EditRubricRoute(rubricId)) },
            { evaluationId, studentId ->
                appNavController.whileOnTop(route) {
                    if (studentId == null) open(EvaluationRoute(evaluationId)) else openGrading(evaluationId, studentId)
                }
            },
            { onCreated, onDismiss -> newClassWindow(onCreated, onDismiss) },
            shareWindow,
        )
    }
}
