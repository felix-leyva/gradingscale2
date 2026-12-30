package de.felixlf.gradingscale2.feature.importer.di

import de.felixlf.gradingscale2.entities.features.import.ImportUIModelWithEvents
import de.felixlf.gradingscale2.entities.features.shared.SharedImportUIModel
import de.felixlf.gradingscale2.entities.features.shared.SharedModeration
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.sharing.SharingAvailability
import de.felixlf.gradingscale2.entities.usecases.GetAllGradeScalesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetAcceptedSharingRulesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetImportedItemsUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.ImportSharedItemUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.importer.api.ImporterScreenEntry
import de.felixlf.gradingscale2.features.import.ImportScreen
import de.felixlf.gradingscale2.features.import.ImportViewModelWithEvents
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
    factory<SharedModeration>()
    factory { create(::provideSharedImportUIModel) }
    viewModel<SharedImportViewModel>()
    single { create(::provideImporterScreenEntry) }
}

/** Without sharing the screen is the plain list of the public grade scales. */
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
            ImportScreen(modifier = modifier)
        }
    }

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
