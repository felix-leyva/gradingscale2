package de.felixlf.gradingscale2.core.ui.di

import androidx.compose.material3.SnackbarHostState
import de.felixlf.gradingscale2.entities.examples.BundledExampleRubric
import de.felixlf.gradingscale2.entities.examples.ResourceBundledExampleRubric
import de.felixlf.gradingscale2.entities.examples.ShippedExamples
import de.felixlf.gradingscale2.entities.usecases.ShowSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.util.AppLanguage
import de.felixlf.gradingscale2.entities.util.GradeScaleGenerator
import de.felixlf.gradingscale2.entities.util.ResourceAppLanguage
import de.felixlf.gradingscale2.entities.util.ResourceGradeScaleGenerator
import de.felixlf.gradingscale2.entities.util.RetiredGradeScales
import de.felixlf.gradingscale2.usecases.ComposeUiTextResolver
import de.felixlf.gradingscale2.usecases.ShowSnackbarUseCaseImpl
import de.felixlf.gradingscale2.usecases.ShowTextSnackbarUseCaseImpl
import de.felixlf.gradingscale2.usecases.UiTextResolver
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

val coreUiModule = module {
    single<SnackbarHostState>()
    single<ShowSnackbarUseCaseImpl>() bind ShowSnackbarUseCase::class
    single<ComposeUiTextResolver>() bind UiTextResolver::class
    single<ShowTextSnackbarUseCaseImpl>() bind ShowTextSnackbarUseCase::class
    single<ResourceGradeScaleGenerator>() binds arrayOf(GradeScaleGenerator::class, RetiredGradeScales::class)
    single<ResourceAppLanguage>() bind AppLanguage::class
    single<ResourceBundledExampleRubric>() binds arrayOf(BundledExampleRubric::class, ShippedExamples::class)
}
