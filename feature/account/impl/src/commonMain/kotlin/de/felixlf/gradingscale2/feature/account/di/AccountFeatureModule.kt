package de.felixlf.gradingscale2.feature.account.di

import de.felixlf.gradingscale2.entities.daos.AccountDeletionDao
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.features.account.announcement.SignInAnnouncement
import de.felixlf.gradingscale2.entities.features.account.common.UnfinishedDeletionCheck
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountUIModel
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountUIModelImpl
import de.felixlf.gradingscale2.entities.features.account.delete.DeletionOffers
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsUIModel
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsUIModelImpl
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelUIModel
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelUIModelImpl
import de.felixlf.gradingscale2.entities.features.account.panel.PanelLookups
import de.felixlf.gradingscale2.entities.features.account.panel.SignOutOffer
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncNoticeUIModel
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncNoticeUIModelImpl
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncUIModel
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncUIModelImpl
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIModel
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIModelImpl
import de.felixlf.gradingscale2.entities.features.account.status.AccountStatusUIModel
import de.felixlf.gradingscale2.entities.features.account.status.AccountStatusUIModelImpl
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesUIModel
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesUIModelImpl
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sync.SyncService
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.entities.sync.setup.SyncSetup
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.sync.transport.SyncServer
import de.felixlf.gradingscale2.entities.usecases.account.AskWhetherAccountIsGoneUseCase
import de.felixlf.gradingscale2.entities.usecases.account.CancelDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.ConfirmAccountGoneUseCase
import de.felixlf.gradingscale2.entities.usecases.account.DeleteAccountUseCase
import de.felixlf.gradingscale2.entities.usecases.account.FinishLocalDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.SignOutOfDeviceUseCase
import de.felixlf.gradingscale2.entities.usecases.account.SignOutUseCase
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.account.api.AccountButtonEntry
import de.felixlf.gradingscale2.feature.account.api.AccountPanelEntry
import de.felixlf.gradingscale2.feature.account.api.AccountRailItemEntry
import de.felixlf.gradingscale2.feature.account.api.DeleteAccountWindowEntry
import de.felixlf.gradingscale2.feature.account.api.FirstSyncNoticeEntry
import de.felixlf.gradingscale2.feature.account.api.FirstSyncWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SignInAnnouncementEntry
import de.felixlf.gradingscale2.feature.account.api.SignInExpiredNoticeEntry
import de.felixlf.gradingscale2.feature.account.api.SignInMethodsWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SignInWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SyncChangesWindowEntry
import de.felixlf.gradingscale2.features.account.delete.DeleteAccountViewModel
import de.felixlf.gradingscale2.features.account.delete.DeleteAccountWindow
import de.felixlf.gradingscale2.features.account.methods.SignInMethodsViewModel
import de.felixlf.gradingscale2.features.account.methods.SignInMethodsWindow
import de.felixlf.gradingscale2.features.account.panel.AccountPanelViewModel
import de.felixlf.gradingscale2.features.account.panel.AccountPanelWindow
import de.felixlf.gradingscale2.features.account.panel.PanelLinks
import de.felixlf.gradingscale2.features.account.setup.FirstSyncCard
import de.felixlf.gradingscale2.features.account.setup.FirstSyncNoticeViewModel
import de.felixlf.gradingscale2.features.account.setup.FirstSyncViewModel
import de.felixlf.gradingscale2.features.account.setup.FirstSyncWindow
import de.felixlf.gradingscale2.features.account.signin.SignInViewModel
import de.felixlf.gradingscale2.features.account.signin.SignInWindow
import de.felixlf.gradingscale2.features.account.status.AccountButton
import de.felixlf.gradingscale2.features.account.status.AccountRailButton
import de.felixlf.gradingscale2.features.account.status.AccountStatusViewModel
import de.felixlf.gradingscale2.features.account.status.StatusNotice
import de.felixlf.gradingscale2.features.account.syncchanges.SyncChangesViewModel
import de.felixlf.gradingscale2.features.account.syncchanges.SyncChangesWindow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.factory
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel
import kotlin.time.Clock

/**
 * Account screens (#103), the account panel (#121) and "What sync changed" (#122). Needs an [AccountService] from the platform. Part of every build,
 * also of those with the release switch off, so nothing here may be created at start.
 */
val accountFeatureModule = module {
    factory { create(::provideSignInUIModel) } bind SignInUIModel::class
    factory { create(::provideSignInMethodsUIModel) } bind SignInMethodsUIModel::class
    factory { create(::provideAccountStatusUIModel) } bind AccountStatusUIModel::class
    factory { create(::provideDeleteAccountUIModel) } bind DeleteAccountUIModel::class
    factory<UnfinishedDeletionCheck>()
    factory<DeletionOffers>()
    viewModel<SignInViewModel>()
    viewModel<SignInMethodsViewModel>()
    viewModel<DeleteAccountViewModel>()
    viewModel<AccountStatusViewModel>()
    factory { create(::provideFirstSyncUIModel) } bind FirstSyncUIModel::class
    factory { create(::provideFirstSyncNoticeUIModel) } bind FirstSyncNoticeUIModel::class
    viewModel<FirstSyncViewModel>()
    viewModel<FirstSyncNoticeViewModel>()
    single<FirstSyncWindowEntry> {
        FirstSyncWindowEntry { isAllowed, leaveScreens, onShowingChange ->
            FirstSyncWindow(isAllowed = isAllowed, leaveScreens = leaveScreens, onShowingChange = onShowingChange)
        }
    }
    single<FirstSyncNoticeEntry> {
        FirstSyncNoticeEntry { modifier, hasNoRubric, isListEmpty, onSignIn, content ->
            FirstSyncCard(modifier, hasNoRubric, isListEmpty, onSignIn, content)
        }
    }
    factory { create(::provideSyncChangesUIModel) } bind SyncChangesUIModel::class
    viewModel<SyncChangesViewModel>()
    single<SyncChangesWindowEntry> {
        SyncChangesWindowEntry { railWidth, onDismiss, onOpenRubric, onOpenClass ->
            SyncChangesWindow(railWidth = railWidth, onDismiss = onDismiss, onOpenRubric = onOpenRubric, onOpenClass = onOpenClass)
        }
    }
    single<SignInWindowEntry> {
        SignInWindowEntry { onDismiss, onDeleteAccount, onMySharedItems ->
            SignInWindow(onDismiss = onDismiss, onDeleteAccount = onDeleteAccount, onMySharedItems = onMySharedItems)
        }
    }
    single<SignInMethodsWindowEntry> { SignInMethodsWindowEntry { onDismiss -> SignInMethodsWindow(onDismiss = onDismiss) } }
    factory<PanelLookups>()
    factory<SignOutOffer>()
    factory { create(::provideAccountPanelUIModel) } bind AccountPanelUIModel::class
    viewModel<AccountPanelViewModel>()
    single<AccountPanelEntry> {
        AccountPanelEntry { railWidth, onDismiss, onSignInAgain, onDeleteAccount, onShowSyncChanges, onSignInMethods,
                            onMySharedItems, onUpdate, leaveScreens,
            ->
            AccountPanelWindow(
                railWidth = railWidth,
                onDismiss = onDismiss,
                links = PanelLinks(
                    onSignInAgain = onSignInAgain,
                    onDeleteAccount = onDeleteAccount,
                    onShowSyncChanges = onShowSyncChanges,
                    onSignInMethods = onSignInMethods,
                    onMySharedItems = onMySharedItems,
                    onUpdate = onUpdate,
                ),
                leaveScreens = leaveScreens,
            )
        }
    }
    single<DeleteAccountWindowEntry> {
        DeleteAccountWindowEntry { onDismiss, onSignIn, leaveScreens ->
            DeleteAccountWindow(onDismiss = onDismiss, onSignIn = onSignIn, leaveScreens = leaveScreens)
        }
    }
    single<AccountButtonEntry> {
        AccountButtonEntry { modifier, onClick -> AccountButton(modifier = modifier, onClick = onClick) }
    }
    single<AccountRailItemEntry> {
        AccountRailItemEntry { modifier, showLabel, onClick ->
            AccountRailButton(modifier = modifier, showLabel = showLabel, onClick = onClick)
        }
    }
    single<SignInExpiredNoticeEntry> {
        SignInExpiredNoticeEntry { modifier, onSignInAgain, onFinishDeletion, onUpdate ->
            StatusNotice(
                modifier = modifier,
                onSignInAgain = onSignInAgain,
                onFinishDeletion = onFinishDeletion,
                onUpdate = onUpdate,
            )
        }
    }
    single<SignInAnnouncement>() bind SignInAnnouncementEntry::class
}

/** Each UIModel owns a main-immediate scope that its ViewModel cancels. */
private fun uiModelScope(
    dispatcherProvider: DispatcherProvider,
): CoroutineScope = CoroutineScope(dispatcherProvider.immediate + SupervisorJob())

private fun provideSignInUIModel(
    dispatcherProvider: DispatcherProvider,
    accountService: AccountService,
    deletionServer: AccountDeletionServer,
    unfinishedDeletionCheck: UnfinishedDeletionCheck,
    signOut: SignOutUseCase,
    syncService: SyncService,
): SignInUIModelImpl = SignInUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
    accountService = accountService,
    deletionServer = deletionServer,
    findUnfinishedDeletion = unfinishedDeletionCheck,
    signOutUseCase = signOut,
    sync = syncService,
)

private fun provideAccountPanelUIModel(
    dispatcherProvider: DispatcherProvider,
    accountService: AccountService,
    deletionServer: AccountDeletionServer,
    deletionDao: AccountDeletionDao,
    localData: LocalDataDao,
    syncService: SyncService,
    setup: SyncSetup,
    syncNotices: SyncNotices,
    devices: AccountDevices,
    lookups: PanelLookups,
    signOutOffer: SignOutOffer,
    signOut: SignOutOfDeviceUseCase,
    askWhetherAccountIsGone: AskWhetherAccountIsGoneUseCase,
): AccountPanelUIModelImpl = AccountPanelUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
    accountService = accountService,
    deletionServer = deletionServer,
    deletionDao = deletionDao,
    localData = localData,
    sync = syncService,
    setup = setup,
    notices = syncNotices,
    devices = devices,
    lookups = lookups,
    signOutOffer = signOutOffer,
    signOutOfDevice = signOut,
    askWhetherAccountIsGone = askWhetherAccountIsGone,
    clock = Clock.System,
)

private fun provideSyncChangesUIModel(
    dispatcherProvider: DispatcherProvider,
    syncNotices: SyncNotices,
    syncService: SyncService,
): SyncChangesUIModelImpl =
    SyncChangesUIModelImpl(scope = uiModelScope(dispatcherProvider), syncNotices = syncNotices, syncService = syncService)

private fun provideSignInMethodsUIModel(
    dispatcherProvider: DispatcherProvider,
    accountService: AccountService,
): SignInMethodsUIModelImpl = SignInMethodsUIModelImpl(uiModelScope(dispatcherProvider), accountService)

private fun provideDeleteAccountUIModel(
    dispatcherProvider: DispatcherProvider,
    accountService: AccountService,
    offers: DeletionOffers,
    deleteAccount: DeleteAccountUseCase,
    finishLocalDeletion: FinishLocalDeletionUseCase,
    cancelDeletion: CancelDeletionUseCase,
    confirmAccountGone: ConfirmAccountGoneUseCase,
    signOut: SignOutUseCase,
): DeleteAccountUIModelImpl = DeleteAccountUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
    accountService = accountService,
    offers = offers,
    deleteAccount = deleteAccount,
    finishLocalDeletion = finishLocalDeletion,
    cancelDeletion = cancelDeletion,
    confirmAccountGone = confirmAccountGone,
    signOut = signOut,
)

private fun provideAccountStatusUIModel(
    dispatcherProvider: DispatcherProvider,
    accountService: AccountService,
    deletionDao: AccountDeletionDao,
    localData: LocalDataDao,
    syncService: SyncService,
    syncNotices: SyncNotices,
): AccountStatusUIModelImpl = AccountStatusUIModelImpl(
    scope = uiModelScope(dispatcherProvider),
    accountService = accountService,
    deletionDao = deletionDao,
    localData = localData,
    syncService = syncService,
    syncNotices = syncNotices,
)

private fun provideFirstSyncUIModel(
    dispatcherProvider: DispatcherProvider,
    setup: SyncSetup,
    syncService: SyncService,
    signOut: SignOutUseCase,
): FirstSyncUIModelImpl = FirstSyncUIModelImpl(uiModelScope(dispatcherProvider), setup, syncService, signOut, Clock.System)

private fun provideFirstSyncNoticeUIModel(
    dispatcherProvider: DispatcherProvider,
    accountService: AccountService,
    setup: SyncSetup,
    syncService: SyncService,
    server: SyncServer,
    localData: LocalDataDao,
): FirstSyncNoticeUIModelImpl =
    FirstSyncNoticeUIModelImpl(uiModelScope(dispatcherProvider), accountService, setup, syncService, server, localData)
