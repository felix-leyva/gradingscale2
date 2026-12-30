package de.felixlf.gradingscale2.feature.gradescales.di

import de.felixlf.gradingscale2.entities.features.export.ExamTableSaver
import de.felixlf.gradingscale2.entities.features.export.ExportExamTableUIModel
import de.felixlf.gradingscale2.entities.features.list.GradeListUIModel
import de.felixlf.gradingscale2.entities.features.list.deletegradescaledialog.DeleteGradeScaleUIModel
import de.felixlf.gradingscale2.entities.features.list.upsertgradedialog.UpsertGradeUIFactory
import de.felixlf.gradingscale2.entities.features.list.upsertgradescaledialog.UpsertGradeScaleUIStateFactory
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricsUsingScaleUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.gradescales.api.GradeScalesScreenEntry
import de.felixlf.gradingscale2.features.list.GradeScaleListScreen
import de.felixlf.gradingscale2.features.list.GradeScaleListViewModel
import de.felixlf.gradingscale2.features.list.deletegradescaledialog.DeleteGradeScaleViewModel
import de.felixlf.gradingscale2.features.list.exportdialog.ExportExamTableViewModel
import de.felixlf.gradingscale2.features.list.upsertgradedialog.UpsertGradeViewModel
import de.felixlf.gradingscale2.features.list.upsertgradescaledialog.UpsertGradeScaleViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.factory
import org.koin.plugin.module.dsl.viewModel

val gradeScalesFeatureModule = module {
    factory<GradeListUIModel>()
    factory<UpsertGradeUIFactory>()
    factory<UpsertGradeScaleUIStateFactory>()
    factory<ExamTableSaver>()
    factory<ExportExamTableUIModel>()
    factory { create(::provideDeleteGradeScaleUIModel) }
    viewModel<GradeScaleListViewModel>()
    viewModel<DeleteGradeScaleViewModel>()
    viewModel<UpsertGradeViewModel>()
    viewModel<UpsertGradeScaleViewModel>()
    viewModel<ExportExamTableViewModel>()
    single<GradeScalesScreenEntry> {
        GradeScalesScreenEntry { modifier, shareWindow, scaleToShow, onScaleShown, onOpenSettings ->
            GradeScaleListScreen(
                modifier = modifier,
                shareWindow = shareWindow,
                scaleToShow = scaleToShow,
                onScaleShown = onScaleShown,
                onOpenSettings = onOpenSettings,
            )
        }
    }
}

private fun provideDeleteGradeScaleUIModel(
    dispatcherProvider: DispatcherProvider,
    getRubricsUsingScale: GetRubricsUsingScaleUseCase,
): DeleteGradeScaleUIModel = DeleteGradeScaleUIModel(
    scope = CoroutineScope(dispatcherProvider.immediate + SupervisorJob()),
    getRubricsUsingScale = getRubricsUsingScale,
)
