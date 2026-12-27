package de.felixlf.gradingscale2.feature.sharing.di

import de.felixlf.gradingscale2.entities.features.sharing.SharePublisher
import de.felixlf.gradingscale2.entities.features.sharing.ShareSource
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIModel
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIModelImpl
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.sharing.api.ShareWindowEntry
import de.felixlf.gradingscale2.features.sharing.ShareViewModel
import de.felixlf.gradingscale2.features.sharing.ShareWindow
import de.felixlf.gradingscale2.uicomponents.country.deviceCountryCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.factory
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

/**
 * "Share a copy" (#130). Needs a [SharedCatalog] and an [AccountService] from the app; whether sharing is offered at
 * all is for the app to decide.
 */
val sharingFeatureModule = module {
    single { create(::provideSharePublisher) }
    factory { create(::provideShareUIModel) } bind ShareUIModel::class
    viewModel<ShareViewModel>()
    single<ShareWindowEntry> {
        ShareWindowEntry { target, onDismiss, signInWindow ->
            ShareWindow(target = target, onDismiss = onDismiss, signInWindow = signInWindow)
        }
    }
}

/** App-lived, so that a publish does not end with the window which started it. */
private fun provideSharePublisher(
    catalog: SharedCatalog,
    showSnackbar: ShowTextSnackbarUseCase,
    dispatcherProvider: DispatcherProvider,
): SharePublisher = SharePublisher(catalog, showSnackbar, CoroutineScope(dispatcherProvider.immediate + SupervisorJob()))

/** Each UIModel owns a main-immediate scope that its ViewModel cancels. */
private fun provideShareUIModel(
    dispatcherProvider: DispatcherProvider,
    getRubric: GetRubricUseCase,
    getGradeScale: GetGradeScaleByIdUseCase,
    publisher: SharePublisher,
    accountService: AccountService,
): ShareUIModelImpl = ShareUIModelImpl(
    scope = CoroutineScope(dispatcherProvider.immediate + SupervisorJob()),
    source = ShareSource(getRubric, getGradeScale),
    publisher = publisher,
    accountService = accountService,
    defaultCountry = deviceCountryCode(),
)
