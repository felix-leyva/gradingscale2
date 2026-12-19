package de.felixlf.gradingscale2.feature.rubric.di

import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListUIModel
import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListUIModelImpl
import de.felixlf.gradingscale2.entities.features.rubric.overview.RubricOverviewUIModel
import de.felixlf.gradingscale2.entities.features.rubric.overview.RubricOverviewUIModelImpl
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorUIModel
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorUIModelImpl
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIModel
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIModelImpl
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.GetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertRubricUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.RubricListScreenEntry
import de.felixlf.gradingscale2.features.rubric.list.RubricListScreen
import de.felixlf.gradingscale2.features.rubric.list.RubricListViewModel
import de.felixlf.gradingscale2.features.rubric.overview.RubricOverviewScreen
import de.felixlf.gradingscale2.features.rubric.overview.RubricOverviewViewModel
import de.felixlf.gradingscale2.features.rubric.wizard.CreateRubricScreen
import de.felixlf.gradingscale2.features.rubric.wizard.CreateRubricViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.viewModel

val rubricFeatureModule = module {
    factory { create(::provideWeightsEditorUIModel) } bind WeightsEditorUIModel::class
    factory { create(::provideCreateRubricUIModel) } bind CreateRubricUIModel::class
    factory { create(::provideRubricListUIModel) } bind RubricListUIModel::class
    factory { create(::provideRubricOverviewUIModel) } bind RubricOverviewUIModel::class
    viewModel<CreateRubricViewModel>()
    viewModel<RubricListViewModel>()
    viewModel<RubricOverviewViewModel>()
    single<RubricListScreenEntry> {
        RubricListScreenEntry { modifier, onCreateRubric, onOpenRubric ->
            RubricListScreen(onCreateRubric = onCreateRubric, onOpenRubric = onOpenRubric, modifier = modifier)
        }
    }
    single<CreateRubricScreenEntry> {
        CreateRubricScreenEntry { modifier, onClose, onRubricSaved ->
            CreateRubricScreen(onClose = onClose, onRubricSaved = onRubricSaved, modifier = modifier)
        }
    }
    single<EditRubricScreenEntry> {
        EditRubricScreenEntry { rubricId, modifier, onBack ->
            RubricOverviewScreen(rubricId = rubricId, onBack = onBack, modifier = modifier)
        }
    }
}

private fun uiModelScope(dispatcherProvider: DispatcherProvider): CoroutineScope =
    CoroutineScope(dispatcherProvider.immediate + SupervisorJob())

private fun provideWeightsEditorUIModel(
    dispatcherProvider: DispatcherProvider,
): WeightsEditorUIModelImpl = WeightsEditorUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
)

private fun provideCreateRubricUIModel(
    dispatcherProvider: DispatcherProvider,
    getAllGradeScales: GetAllGradeScalesUseCase,
    getLastSelectedGradeScaleId: GetLastSelectedGradeScaleIdUseCase,
    upsertRubric: UpsertRubricUseCase,
    showSnackbar: ShowSnackbarUseCase,
): CreateRubricUIModelImpl = CreateRubricUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
    getAllGradeScales = getAllGradeScales,
    getLastSelectedGradeScaleId = getLastSelectedGradeScaleId,
    upsertRubric = upsertRubric,
    showSnackbar = showSnackbar,
)

private fun provideRubricListUIModel(
    dispatcherProvider: DispatcherProvider,
    getRubrics: GetRubricsUseCase,
): RubricListUIModelImpl = RubricListUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
    getRubrics = getRubrics,
)

private fun provideRubricOverviewUIModel(
    dispatcherProvider: DispatcherProvider,
    getRubric: GetRubricUseCase,
    getGradeScaleById: GetGradeScaleByIdUseCase,
): RubricOverviewUIModelImpl = RubricOverviewUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
    getRubric = getRubric,
    getGradeScaleById = getGradeScaleById,
)
