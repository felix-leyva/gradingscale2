package de.felixlf.gradingscale2.feature.export.di

import de.felixlf.gradingscale2.entities.features.gradeexport.ClassExportUIModel
import de.felixlf.gradingscale2.entities.features.gradeexport.ClassExportUIModelImpl
import de.felixlf.gradingscale2.entities.features.gradeexport.EvaluationExportUIModel
import de.felixlf.gradingscale2.entities.features.gradeexport.EvaluationExportUIModelImpl
import de.felixlf.gradingscale2.entities.features.gradeexport.TableDelivery
import de.felixlf.gradingscale2.entities.features.gradeexport.TableExportTexts
import de.felixlf.gradingscale2.entities.usecases.GetEvaluationGradesUseCase
import de.felixlf.gradingscale2.entities.usecases.GetResultRoundingUseCase
import de.felixlf.gradingscale2.entities.usecases.classes.GetClassUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.export.api.ClassExportWindowEntry
import de.felixlf.gradingscale2.feature.export.api.EvaluationExportWindowEntry
import de.felixlf.gradingscale2.features.gradeexport.ClassExportViewModel
import de.felixlf.gradingscale2.features.gradeexport.ClassExportWindow
import de.felixlf.gradingscale2.features.gradeexport.ComposeTableExportTexts
import de.felixlf.gradingscale2.features.gradeexport.EvaluationExportViewModel
import de.felixlf.gradingscale2.features.gradeexport.EvaluationExportWindow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

/** Grade tables as a file or for the clipboard (#134). Needs an `ExportFileSaver` and a `TableClipboardExporter` from the app. */
val exportFeatureModule = module {
    single<ComposeTableExportTexts>() bind TableExportTexts::class
    single<TableDelivery>()
    factory { create(::provideEvaluationExportUIModel) } bind EvaluationExportUIModel::class
    factory { create(::provideClassExportUIModel) } bind ClassExportUIModel::class
    viewModel<EvaluationExportViewModel>()
    viewModel<ClassExportViewModel>()
    single<EvaluationExportWindowEntry> {
        EvaluationExportWindowEntry { id, onDismiss -> EvaluationExportWindow(evaluationId = id, onDismiss = onDismiss) }
    }
    single<ClassExportWindowEntry> {
        ClassExportWindowEntry { id, onDismiss -> ClassExportWindow(classId = id, onDismiss = onDismiss) }
    }
}

/** Each UIModel owns a main-immediate scope that its ViewModel cancels. */
private fun provideEvaluationExportUIModel(
    dispatcherProvider: DispatcherProvider,
    getEvaluationGrades: GetEvaluationGradesUseCase,
    getResultRounding: GetResultRoundingUseCase,
    delivery: TableDelivery,
): EvaluationExportUIModelImpl = EvaluationExportUIModelImpl(
    scope = CoroutineScope(dispatcherProvider.immediate + SupervisorJob()),
    getEvaluationGrades = getEvaluationGrades,
    getResultRounding = getResultRounding,
    delivery = delivery,
)

private fun provideClassExportUIModel(
    dispatcherProvider: DispatcherProvider,
    getClass: GetClassUseCase,
    getEvaluationGrades: GetEvaluationGradesUseCase,
    getResultRounding: GetResultRoundingUseCase,
    delivery: TableDelivery,
): ClassExportUIModelImpl = ClassExportUIModelImpl(
    scope = CoroutineScope(dispatcherProvider.immediate + SupervisorJob()),
    getClass = getClass,
    getEvaluationGrades = getEvaluationGrades,
    getResultRounding = getResultRounding,
    delivery = delivery,
)
