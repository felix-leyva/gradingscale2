package de.felixlf.gradingscale2.coachmark

import androidx.compose.material3.SnackbarHostState
import arrow.core.Either
import arrow.core.None
import arrow.core.Some
import arrow.core.right
import de.felixlf.gradingscale2.core.presentation.di.presentationModule
import de.felixlf.gradingscale2.entities.coachmark.CoachMarkScreen
import de.felixlf.gradingscale2.entities.models.GradeScale
import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import de.felixlf.gradingscale2.entities.models.remote.RemoteError
import de.felixlf.gradingscale2.entities.models.weightedgrade.WeightedGrade
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.usecases.DeleteGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.DeleteWeightedGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetAllWeightedGradesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.GetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.GetRemoteGradeScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.GetRemoteGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.ImportRemoteGradeScaleIntoDbUseCase
import de.felixlf.gradingscale2.entities.usecases.SetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.TrackErrorUseCase
import de.felixlf.gradingscale2.entities.usecases.UpsertWeightedGradeUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetImportedItemsUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.calculator.di.calculatorFeatureModule
import de.felixlf.gradingscale2.feature.classes.api.NewClassWindowEntry
import de.felixlf.gradingscale2.feature.gradescales.di.gradeScalesFeatureModule
import de.felixlf.gradingscale2.feature.importer.di.importerFeatureModule
import de.felixlf.gradingscale2.feature.rubric.api.EvaluationListScreenEntry
import de.felixlf.gradingscale2.feature.weightedcalculator.di.weightedCalculatorFeatureModule
import de.felixlf.gradingscale2.navigation.MainDispatchers
import de.felixlf.gradingscale2.navigation.TestGradeScales
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * The real screens of the main tabs that have help marks, but not of the three parts (see [CoachMarkPartsWorld]), and what the device
 * remembers of them.
 */
internal class CoachMarkTestWorld(
    seenAtStart: Set<CoachMarkScreen> = emptySet(),
    scales: PersistentList<GradeScale> = persistentListOf(TestGradeScales.first, TestGradeScales.second),
    /** What a screen selects is not stored, so that the calculator can start without a scale. */
    private val lastSelectedId: String? = TestGradeScales.first.id,
    private val weightedGrades: ImmutableList<WeightedGrade> = persistentListOf(),
) {
    val seen = MutableStateFlow(seenAtStart)
    val scales = MutableStateFlow(scales)

    /** What the server answers when Import asks for its list. */
    var remoteScales: Either<RemoteError, ImmutableList<CountryGradingScales>> = persistentListOf(
        CountryGradingScales("Germany", listOf("School scale", "University scale")),
        CountryGradingScales("Spain", listOf("Primary scale")),
    ).right()

    val modules: List<Module> = listOf(
        presentationModule,
        calculatorFeatureModule,
        gradeScalesFeatureModule,
        weightedCalculatorFeatureModule,
        importerFeatureModule,
        seenCoachMarksModule(seen),
        module {
            single { SharingAvailability(isAvailable = false) }
            single { SnackbarHostState() }
            single<DispatcherProvider> { MainDispatchers }
            single { GetAllGradeScalesUseCase { this@CoachMarkTestWorld.scales.map { it.toImmutableList() } } }
            single { GetGradeScaleByIdUseCase { id -> this@CoachMarkTestWorld.scales.map { list -> list.firstOrNull { it.id == id } } } }
            single { GetLastSelectedGradeScaleIdUseCase { lastSelectedId } }
            single { SetLastSelectedGradeScaleIdUseCase { Some(Unit) } }
            single { DeleteGradeScaleUseCase { Some(Unit) } }
            single { GetAllWeightedGradesUseCase { flowOf(weightedGrades) } }
            single { UpsertWeightedGradeUseCase { Some(1) } }
            single { DeleteWeightedGradeUseCase { Some(Unit) } }
            single { GetRemoteGradeScalesUseCase { remoteScales } }
            single { GetRemoteGradeScaleUseCase { error("not used") } }
            single { ImportRemoteGradeScaleIntoDbUseCase { None } }
            single { TrackErrorUseCase { _, _, _ -> } }
            single { GetImportedItemsUseCase { flowOf(persistentListOf()) } }
            single { ShowSnackbarUseCase { _, _, _ -> ShowSnackbarUseCase.SnackbarResult.Dismissed } }
            single { EvaluationListScreenEntry { _, _, _, _, _, _ -> } }
            single { NewClassWindowEntry { _, _ -> } }
        },
    )
}
