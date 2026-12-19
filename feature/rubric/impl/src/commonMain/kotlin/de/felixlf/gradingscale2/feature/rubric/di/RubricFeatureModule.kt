package de.felixlf.gradingscale2.feature.rubric.di

import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorUIModel
import de.felixlf.gradingscale2.entities.features.rubric.weights.WeightsEditorUIModelImpl
import de.felixlf.gradingscale2.feature.rubric.api.RubricListScreenEntry
import de.felixlf.gradingscale2.features.rubric.RubricListScreen
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.factory

val rubricFeatureModule = module {
    factory<WeightsEditorUIModelImpl>() bind WeightsEditorUIModel::class
    single<RubricListScreenEntry> {
        RubricListScreenEntry { modifier ->
            RubricListScreen(modifier = modifier)
        }
    }
}
