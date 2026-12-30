package de.felixlf.gradingscale2.feature.importer.di

import de.felixlf.gradingscale2.entities.features.examples.ExampleRubricsUIModel
import de.felixlf.gradingscale2.entities.features.import.ImportUIModelWithEvents
import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIModel
import de.felixlf.gradingscale2.entities.features.shared.SharedModeration
import de.felixlf.gradingscale2.entities.network.ExampleRubricApi
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetLastSelectedGradeScaleIdUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.ImportExampleRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetAcceptedSharingRulesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetImportedItemsUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.ImportSharedItemUseCase
import de.felixlf.gradingscale2.entities.util.AppLanguage
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.importer.api.ImporterScreenEntry
import de.felixlf.gradingscale2.features.import.ImportScreen
import de.felixlf.gradingscale2.features.import.ImportViewModelWithEvents
import de.felixlf.gradingscale2.features.import.examples.ExampleRubricsScreen
import de.felixlf.gradingscale2.features.import.examples.ExampleRubricsViewModel
import de.felixlf.gradingscale2.features.import.examples.PublicImportScreen
import de.felixlf.gradingscale2.features.import.shared.SharedImportScreen
import de.felixlf.gradingscale2.features.import.shared.SharedImportViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.factory
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

val importerFeatureModule = module {
    factory<ImportUIModelWithEvents>()
    viewModel<ImportViewModelWithEvents>()
    factory { create(::provideExampleRubricsUIModel) }
    viewModel<ExampleRubricsViewModel>()
    factory<SharedModeration>()
    factory { create(::provideSharedImportUIModel) }
    viewModel<SharedImportViewModel>()
    single { create(::provideImporterScreenEntry) }
}

/** Without sharing the screen offers what the app itself has: the public grade scales and the example rubrics (#350). */
private fun provideImporterScreenEntry(sharing: SharingAvailability): ImporterScreenEntry =
    ImporterScreenEntry { modifier, place, onPlaceChange, onImported, onOpenCopy, moderation, rulesWindow ->
        if (sharing.isAvailable) {
            SharedImportScreen(
                place = place,
                onPlaceChange = onPlaceChange,
                onImported = onImported,
                onOpenCopy = onOpenCopy,
                moderation = moderation,
                rulesWindow = rulesWindow,
                modifier = modifier,
            )
        } else {
            PublicImportScreen(
                part = place.part,
                onSelectPart = { onPlaceChange(place.copy(part = it)) },
                gradeScales = { ImportScreen() },
                rubrics = { ExampleRubricsScreen(onOpenCopy) },
                modifier = modifier,
            )
        }
    }

private fun provideExampleRubricsUIModel(
    dispatcherProvider: DispatcherProvider,
    api: ExampleRubricApi,
    appLanguage: AppLanguage,
    importExampleRubric: ImportExampleRubricUseCase,
    getAllGradeScales: GetAllGradeScalesUseCase,
    getLastSelectedGradeScaleId: GetLastSelectedGradeScaleIdUseCase,
): ExampleRubricsUIModel = ExampleRubricsUIModel(
    scope = CoroutineScope(dispatcherProvider.immediate + SupervisorJob()),
    api = api,
    appLanguage = appLanguage,
    importExampleRubric = importExampleRubric,
    getAllGradeScales = getAllGradeScales,
    getLastSelectedGradeScaleId = getLastSelectedGradeScaleId,
)

private fun provideSharedImportUIModel(
    dispatcherProvider: DispatcherProvider,
    catalog: SharedCatalog,
    importSharedItem: ImportSharedItemUseCase,
    getImportedItems: GetImportedItemsUseCase,
    getAllGradeScales: GetAllGradeScalesUseCase,
    getAcceptedSharingRules: GetAcceptedSharingRulesUseCase,
    moderation: SharedModeration,
): SharedImportUIModel = SharedImportUIModel(
    scope = CoroutineScope(dispatcherProvider.immediate + SupervisorJob()),
    catalog = catalog,
    importSharedItem = importSharedItem,
    getImportedItems = getImportedItems,
    getAllGradeScales = getAllGradeScales,
    getAcceptedSharingRules = getAcceptedSharingRules,
    moderation = moderation,
)
