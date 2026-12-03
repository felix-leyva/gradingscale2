package de.felixlf.gradingscale2.feature.rubric.di

import de.felixlf.gradingscale2.feature.rubric.api.RubricListScreenEntry
import de.felixlf.gradingscale2.features.rubric.RubricListScreen
import org.koin.dsl.module

val rubricFeatureModule = module {
    single<RubricListScreenEntry> {
        RubricListScreenEntry { modifier ->
            RubricListScreen(modifier = modifier)
        }
    }
}
