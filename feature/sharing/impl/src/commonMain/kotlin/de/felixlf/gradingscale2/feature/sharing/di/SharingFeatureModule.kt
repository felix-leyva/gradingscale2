package de.felixlf.gradingscale2.feature.sharing.di

import de.felixlf.gradingscale2.entities.features.sharing.MySharedUIModel
import de.felixlf.gradingscale2.entities.features.sharing.MySharedUIModelImpl
import de.felixlf.gradingscale2.entities.features.sharing.ReportUIModel
import de.felixlf.gradingscale2.entities.features.sharing.ReportUIModelImpl
import de.felixlf.gradingscale2.entities.features.sharing.SharePublisher
import de.felixlf.gradingscale2.entities.features.sharing.ShareRulesGate
import de.felixlf.gradingscale2.entities.features.sharing.ShareSource
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIModel
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIModelImpl
import de.felixlf.gradingscale2.entities.features.sharing.SharingCalls
import de.felixlf.gradingscale2.entities.features.sharing.SharingRulesUIModel
import de.felixlf.gradingscale2.entities.features.sharing.SharingRulesUIModelImpl
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sharing.SharedCatalog
import de.felixlf.gradingscale2.entities.usecases.GetGradeScaleByIdUseCase
import de.felixlf.gradingscale2.entities.usecases.ShowTextSnackbarUseCase
import de.felixlf.gradingscale2.entities.usecases.rubric.GetRubricUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.AcceptSharingRulesUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.GetAcceptedSharingRulesUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.sharing.api.BlockQuestionEntry
import de.felixlf.gradingscale2.feature.sharing.api.ModerationMenuEntry
import de.felixlf.gradingscale2.feature.sharing.api.MySharedItemsWindowEntry
import de.felixlf.gradingscale2.feature.sharing.api.PersonReportWindowEntry
import de.felixlf.gradingscale2.feature.sharing.api.ReportWindowEntry
import de.felixlf.gradingscale2.feature.sharing.api.ShareWindowEntry
import de.felixlf.gradingscale2.feature.sharing.api.SharingRulesWindowEntry
import de.felixlf.gradingscale2.features.sharing.BlockQuestionWindow
import de.felixlf.gradingscale2.features.sharing.ModerationMenu
import de.felixlf.gradingscale2.features.sharing.MySharedItemsWindow
import de.felixlf.gradingscale2.features.sharing.MySharedViewModel
import de.felixlf.gradingscale2.features.sharing.PersonReportWindow
import de.felixlf.gradingscale2.features.sharing.ReportViewModel
import de.felixlf.gradingscale2.features.sharing.ReportWindow
import de.felixlf.gradingscale2.features.sharing.ShareViewModel
import de.felixlf.gradingscale2.features.sharing.ShareWindow
import de.felixlf.gradingscale2.features.sharing.SharingRulesAcceptWindow
import de.felixlf.gradingscale2.features.sharing.SharingRulesReadingWindow
import de.felixlf.gradingscale2.features.sharing.SharingRulesViewModel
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
 * "Share a copy" (#130), "My shared items" and "Report" (#131), and the sharing rules, the
 * report of a person and the question before a block (#298). Needs a [SharedCatalog]
 * and an [AccountService] from the app; whether sharing is offered at all is for the app to decide.
 */
val sharingFeatureModule = module {
    single { create(::provideSharePublisher) }
    factory { create(::provideShareRulesGate) }
    factory { create(::provideShareUIModel) } bind ShareUIModel::class
    viewModel<ShareViewModel>()
    single { create(::provideSharingCalls) }
    factory { create(::provideMySharedUIModel) } bind MySharedUIModel::class
    viewModel<MySharedViewModel>()
    single<MySharedItemsWindowEntry> { MySharedItemsWindowEntry { onDismiss -> MySharedItemsWindow(onDismiss = onDismiss) } }
    factory { create(::provideReportUIModel) } bind ReportUIModel::class
    viewModel<ReportViewModel>()
    factory { create(::provideSharingRulesUIModel) } bind SharingRulesUIModel::class
    viewModel<SharingRulesViewModel>()
    single<SharingRulesWindowEntry> {
        SharingRulesWindowEntry { isReading, onAccepted, onDismiss ->
            if (isReading) {
                SharingRulesReadingWindow(onDismiss = onDismiss)
            } else {
                SharingRulesAcceptWindow(onAccepted = onAccepted, onDismiss = onDismiss)
            }
        }
    }
    single<ReportWindowEntry> {
        ReportWindowEntry { id, type, onDismiss -> ReportWindow(id = id, type = type, onDismiss = onDismiss) }
    }
    single<ModerationMenuEntry> {
        ModerationMenuEntry { target, expanded, onDismiss, onReportItem, onHide, onReportPerson, onBlock ->
            ModerationMenu(target, expanded, onDismiss, onReportItem, onHide, onReportPerson, onBlock)
        }
    }
    single<PersonReportWindowEntry> {
        PersonReportWindowEntry { target, onDismiss -> PersonReportWindow(target = target, onDismiss = onDismiss) }
    }
    single<BlockQuestionEntry> {
        BlockQuestionEntry { target, onBlock, onDismiss -> BlockQuestionWindow(target.type, onBlock, onDismiss) }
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
    rules: ShareRulesGate,
    accountService: AccountService,
): ShareUIModelImpl = ShareUIModelImpl(
    scope = CoroutineScope(dispatcherProvider.immediate + SupervisorJob()),
    source = ShareSource(getRubric, getGradeScale),
    publisher = publisher,
    rules = rules,
    accountService = accountService,
    defaultCountry = deviceCountryCode(),
)

/** App-lived, like the publisher. */
private fun provideSharingCalls(
    catalog: SharedCatalog,
    showSnackbar: ShowTextSnackbarUseCase,
    dispatcherProvider: DispatcherProvider,
): SharingCalls = SharingCalls(catalog, showSnackbar, CoroutineScope(dispatcherProvider.immediate + SupervisorJob()))

private fun provideShareRulesGate(
    getAcceptedRules: GetAcceptedSharingRulesUseCase,
    acceptRules: AcceptSharingRulesUseCase,
): ShareRulesGate = ShareRulesGate(getAcceptedRules, acceptRules)

private fun provideSharingRulesUIModel(
    dispatcherProvider: DispatcherProvider,
    getAcceptedRules: GetAcceptedSharingRulesUseCase,
    acceptRules: AcceptSharingRulesUseCase,
): SharingRulesUIModelImpl = SharingRulesUIModelImpl(
    scope = CoroutineScope(dispatcherProvider.immediate + SupervisorJob()),
    getAcceptedRules = getAcceptedRules,
    acceptRules = acceptRules,
)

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
