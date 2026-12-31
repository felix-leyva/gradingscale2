package de.felixlf.gradingscale2.feature.settings.di

import de.felixlf.gradingscale2.entities.features.settings.SettingsUIModel
import de.felixlf.gradingscale2.entities.features.settings.SettingsUIModelImpl
import de.felixlf.gradingscale2.entities.usecases.GetCalculationSettingsUseCase
import de.felixlf.gradingscale2.entities.usecases.SetChosenGradePercentageUseCase
import de.felixlf.gradingscale2.entities.usecases.SetShownDecimalsUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.settings.api.SettingsWindowEntry
import de.felixlf.gradingscale2.features.settings.SettingsViewModel
import de.felixlf.gradingscale2.features.settings.SettingsWindow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.viewModel

/** The settings of the app (#396). */
val settingsFeatureModule = module {
    factory { create(::provideSettingsUIModel) } bind SettingsUIModel::class
    viewModel<SettingsViewModel>()
    single<SettingsWindowEntry> {
        SettingsWindowEntry { onDismiss, accountRow -> SettingsWindow(onDismiss = onDismiss, accountRow = accountRow) }
    }
}

/** The UIModel owns a main-immediate scope that its ViewModel cancels. */
private fun provideSettingsUIModel(
    dispatcherProvider: DispatcherProvider,
    getSettings: GetCalculationSettingsUseCase,
    setChosenGrade: SetChosenGradePercentageUseCase,
    setShownDecimals: SetShownDecimalsUseCase,
): SettingsUIModelImpl = SettingsUIModelImpl(
    scope = CoroutineScope(dispatcherProvider.immediate + SupervisorJob()),
    getSettings = getSettings,
    setChosenGrade = setChosenGrade,
    setShownDecimals = setShownDecimals,
)
