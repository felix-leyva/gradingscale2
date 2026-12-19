package de.felixlf.gradingscale2.feature.rubric.di

import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorUIModel
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorUIModelImpl
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.rubric.api.RubricListScreenEntry
import de.felixlf.gradingscale2.features.rubric.RubricListScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

val rubricFeatureModule = module {
    factory { create(::provideWeightsEditorUIModel) } bind WeightsEditorUIModel::class
    single<RubricListScreenEntry> {
        RubricListScreenEntry { modifier ->
            RubricListScreen(modifier = modifier)
        }
    }
}

private fun provideWeightsEditorUIModel(
    dispatcherProvider: DispatcherProvider,
): WeightsEditorUIModelImpl = WeightsEditorUIModelImpl(
    scope = CoroutineScope(dispatcherProvider.immediate + SupervisorJob()),
)
