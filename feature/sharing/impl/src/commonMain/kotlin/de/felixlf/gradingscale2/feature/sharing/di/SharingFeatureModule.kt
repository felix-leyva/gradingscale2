package de.felixlf.gradingscale2.feature.sharing.di

import de.felixlf.gradingscale2.entities.features.sharing.MySharedUIModel
import de.felixlf.gradingscale2.entities.features.sharing.MySharedUIModelImpl
import de.felixlf.gradingscale2.entities.features.sharing.ReportUIModel
import de.felixlf.gradingscale2.entities.features.sharing.ReportUIModelImpl
import de.felixlf.gradingscale2.entities.features.sharing.SharePublisher
import de.felixlf.gradingscale2.entities.features.sharing.ShareSource
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIModel
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIModelImpl
import de.felixlf.gradingscale2.entities.features.sharing.SharingCalls
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.sharing.api.ReportWindowEntry
import de.felixlf.gradingscale2.feature.sharing.api.ShareWindowEntry
import de.felixlf.gradingscale2.features.sharing.MySharedViewModel
import de.felixlf.gradingscale2.features.sharing.ReportViewModel
import de.felixlf.gradingscale2.features.sharing.ReportWindow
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
 * "Share a copy" (#130), "My shared items" and "Report" (#131). Needs a [SharedCatalog] and an [AccountService] from
 * the app; whether sharing is offered at all is for the app to decide.
 */
val sharingFeatureModule = module {
    single { create(::provideSharePublisher) }
    factory { create(::provideShareUIModel) } bind ShareUIModel::class
    viewModel<ShareViewModel>()
    single { create(::provideSharingCalls) }
    factory { create(::provideMySharedUIModel) } bind MySharedUIModel::class
    viewModel<MySharedViewModel>()
    factory { create(::provideReportUIModel) } bind ReportUIModel::class
    viewModel<ReportViewModel>()
    single<ReportWindowEntry> {
        ReportWindowEntry { id, type, onDismiss -> ReportWindow(id = id, type = type, onDismiss = onDismiss) }
    }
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

/** App-lived, like the publisher. */
private fun provideSharingCalls(
    catalog: SharedCatalog,
    showSnackbar: ShowTextSnackbarUseCase,
    dispatcherProvider: DispatcherProvider,
): SharingCalls = SharingCalls(catalog, showSnackbar, CoroutineScope(dispatcherProvider.immediate + SupervisorJob()))

private fun provideMySharedUIModel(
    dispatcherProvider: DispatcherProvider,
    calls: SharingCalls,
    accountService: AccountService,
): MySharedUIModelImpl = MySharedUIModelImpl(
    scope = CoroutineScope(dispatcherProvider.immediate + SupervisorJob()),
    calls = calls,
    accountService = accountService,
)

private fun provideReportUIModel(dispatcherProvider: DispatcherProvider, calls: SharingCalls): ReportUIModelImpl =
    ReportUIModelImpl(scope = CoroutineScope(dispatcherProvider.immediate + SupervisorJob()), calls = calls)
