package de.felixlf.gradingscale2.feature.rubric.di

import androidx.lifecycle.SavedStateHandle
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIModel
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditRubricUIModelImpl
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorSync
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorSyncImpl
import de.felixlf.gradingscale2.entities.features.rubric.editor.EditorSyncOff
import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListUIModel
import de.felixlf.gradingscale2.entities.features.rubric.list.RubricListUIModelImpl
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorUIModel
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorUIModelImpl
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIModel
import de.felixlf.gradingscale2.entities.features.rubric.wizard.CreateRubricUIModelImpl
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import de.felixlf.gradingscale2.entities.sync.RubricArrivals
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.CanRestoreDeletedScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.CombineWithStoredRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.DeleteRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.DuplicateRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetCriteriaGradeCountUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUsageUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.RestoreDeletedScaleUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.SaveEditedRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.UpsertRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetImportedItemsUseCase
import de.felixlf.gradingscale2.entities.usecases.sync.GetSyncWordUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.rubric.api.CreateRubricScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.EditRubricScreenEntry
import de.felixlf.gradingscale2.feature.rubric.api.RubricListScreenEntry
import de.felixlf.gradingscale2.features.rubric.editor.EditRubricScreen
import de.felixlf.gradingscale2.features.rubric.editor.EditRubricViewModel
import de.felixlf.gradingscale2.features.rubric.list.RubricListScreen
import de.felixlf.gradingscale2.features.rubric.list.RubricListViewModel
import de.felixlf.gradingscale2.features.rubric.wizard.CreateRubricScreen
import de.felixlf.gradingscale2.features.rubric.wizard.CreateRubricViewModel
import de.felixlf.gradingscale2.features.rubric.wizard.WizardSavedState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.viewModel

val rubricFeatureModule = module {
    includes(evaluationFeatureModule)
    factory { create(::provideWeightsEditorUIModel) } bind WeightsEditorUIModel::class
    factory { create(::provideCreateRubricUIModel) } bind CreateRubricUIModel::class
    factory { create(::provideRubricListUIModel) } bind RubricListUIModel::class
    factory { create(::provideEditRubricUIModel) } bind EditRubricUIModel::class
    single { create(::provideEditorSync) }
    viewModel<CreateRubricViewModel>()
    viewModel<RubricListViewModel>()
    viewModel<EditRubricViewModel>()
    single<RubricListScreenEntry> {
        RubricListScreenEntry { modifier, onCreateRubric, onOpenRubric, onFindShared ->
            RubricListScreen(
                onCreateRubric = onCreateRubric,
                onOpenRubric = onOpenRubric,
                onFindShared = onFindShared,
                modifier = modifier,
            )
        }
    }
    single<CreateRubricScreenEntry> {
        CreateRubricScreenEntry { modifier, onClose, onRubricSaved ->
            CreateRubricScreen(onClose = onClose, onRubricSaved = onRubricSaved, modifier = modifier)
        }
    }
    single<EditRubricScreenEntry> {
        EditRubricScreenEntry { rubricId, modifier, onBack, onOpenRubric, onStartGrading, newClassWindow, shareWindow ->
            EditRubricScreen(
                rubricId = rubricId,
                onBack = onBack,
                onOpenRubric = onOpenRubric,
                onStartGrading = onStartGrading,
                newClassWindow = newClassWindow,
                modifier = modifier,
                shareWindow = shareWindow,
            )
        }
    }
}

/** One scope per UIModel instance, owned by its ViewModel (immediate dispatcher, as the editor needs). */
internal fun uiModelScope(dispatcherProvider: DispatcherProvider): CoroutineScope =
    CoroutineScope(dispatcherProvider.immediate + SupervisorJob())

private fun provideWeightsEditorUIModel(
    dispatcherProvider: DispatcherProvider,
): WeightsEditorUIModelImpl = WeightsEditorUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
)

/** Koin passes on the ViewModel's own [SavedStateHandle], so the UIModel starts from what that ViewModel saved. */
private fun provideCreateRubricUIModel(
    savedStateHandle: SavedStateHandle,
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
    restored = WizardSavedState.restore(savedStateHandle),
)

private fun provideRubricListUIModel(
    dispatcherProvider: DispatcherProvider,
    getRubrics: GetRubricsUseCase,
    getImportedItems: GetImportedItemsUseCase,
): RubricListUIModelImpl = RubricListUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
    getRubrics = getRubrics,
    getImportedItems = getImportedItems,
)

private fun provideEditRubricUIModel(
    dispatcherProvider: DispatcherProvider,
    getRubric: GetRubricUseCase,
    getAllGradeScales: GetAllGradeScalesUseCase,
    getRubricUsage: GetRubricUsageUseCase,
    getCriteriaGradeCount: GetCriteriaGradeCountUseCase,
    saveEditedRubric: SaveEditedRubricUseCase,
    duplicateRubric: DuplicateRubricUseCase,
    deleteRubric: DeleteRubricUseCase,
    canRestoreDeletedScale: CanRestoreDeletedScaleUseCase,
    restoreDeletedScale: RestoreDeletedScaleUseCase,
    combineWithStoredRubric: CombineWithStoredRubricUseCase,
    editorSync: EditorSync,
    showSnackbar: ShowSnackbarUseCase,
    getSyncWord: GetSyncWordUseCase,
): EditRubricUIModelImpl = EditRubricUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
    getRubric = getRubric,
    getAllGradeScales = getAllGradeScales,
    getRubricUsage = getRubricUsage,
    getCriteriaGradeCount = getCriteriaGradeCount,
    saveEditedRubric = saveEditedRubric,
    duplicateRubric = duplicateRubric,
    deleteRubric = deleteRubric,
    canRestoreDeletedScale = canRestoreDeletedScale,
    restoreDeletedScale = restoreDeletedScale,
    combineWithStoredRubric = combineWithStoredRubric,
    editorSync = editorSync,
    showSnackbar = showSnackbar,
    getSyncWord = getSyncWord,
)

/** The release switch (#225) is asked first: a build without accounts creates nothing that belongs to sync. */
private fun provideEditorSync(
    accountFeatures: AccountFeatures,
    arrivals: Lazy<RubricArrivals>,
    notices: Lazy<SyncNotices>,
    devices: Lazy<AccountDevices>,
): EditorSync = if (accountFeatures.isEnabled) {
    EditorSyncImpl(arrivals.value, notices.value, devices.value)
} else {
    EditorSyncOff
}
