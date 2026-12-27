package de.felixlf.gradingscale2.feature.export.di

import de.felixlf.gradingscale2.entities.features.dataexport.ExportAttempt
import de.felixlf.gradingscale2.entities.features.dataexport.ExportFilesBuilder
import de.felixlf.gradingscale2.entities.features.dataexport.ExportUIModel
import de.felixlf.gradingscale2.entities.features.dataexport.ExportUIModelImpl
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.usecases.GetExportSummaryUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.export.api.ExportWindowEntry
import de.felixlf.gradingscale2.features.dataexport.ExportViewModel
import de.felixlf.gradingscale2.features.dataexport.ExportWindow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

/** "Export my data" (#134). Needs an [ExportFileSaver] from the app. */
val exportFeatureModule = module {
    single<ExportFilesBuilder>()
    single<ExportAttempt>()
    factory { create(::provideExportUIModel) } bind ExportUIModel::class
    viewModel<ExportViewModel>()
    single<ExportWindowEntry> { ExportWindowEntry { onDismiss -> ExportWindow(onDismiss = onDismiss) } }
}

/** Each UIModel owns a main-immediate scope that its ViewModel cancels. */
private fun provideExportUIModel(
    dispatcherProvider: DispatcherProvider,
    getSummary: GetExportSummaryUseCase,
    attempt: ExportAttempt,
    saver: ExportFileSaver,
): ExportUIModelImpl = ExportUIModelImpl(
    scope = CoroutineScope(dispatcherProvider.immediate + SupervisorJob()),
    getSummary = getSummary,
    attempt = attempt,
    saver = saver,
)
