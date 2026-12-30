package de.felixlf.gradingscale2.feature.settings.di

import de.felixlf.gradingscale2.feature.settings.api.SettingsWindowEntry
import de.felixlf.gradingscale2.features.settings.SettingsWindow
import org.koin.dsl.module

/** The settings of the app (#396). Needs nothing from the app. */
val settingsFeatureModule = module {
    single<SettingsWindowEntry> { SettingsWindowEntry { onDismiss -> SettingsWindow(onDismiss = onDismiss) } }
}
