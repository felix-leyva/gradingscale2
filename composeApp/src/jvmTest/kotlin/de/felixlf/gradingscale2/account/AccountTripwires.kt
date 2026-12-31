package de.felixlf.gradingscale2.account

import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.sharing.AccountShares
import de.felixlf.gradingscale2.entities.sharing.AnonymousShares
import de.felixlf.gradingscale2.entities.sync.RubricArrivals
import de.felixlf.gradingscale2.entities.sync.device.AccountDevices
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotices
import de.felixlf.gradingscale2.entities.sync.transport.AccountDeletionServer
import de.felixlf.gradingscale2.entities.usecases.account.GetUnfinishedDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.ResumeDeletionUseCase
import de.felixlf.gradingscale2.entities.usecases.account.WatchAccountDeletedElsewhereUseCase
import de.felixlf.gradingscale2.entities.usecases.sharing.HandOverSharesUseCase
import de.felixlf.gradingscale2.feature.account.api.AccountPanelEntry
import de.felixlf.gradingscale2.feature.account.api.AccountSettingsRowEntry
import de.felixlf.gradingscale2.feature.account.api.AccountWarningMarkEntry
import de.felixlf.gradingscale2.feature.account.api.DeleteAccountWindowEntry
import de.felixlf.gradingscale2.feature.account.api.FirstSyncNoticeEntry
import de.felixlf.gradingscale2.feature.account.api.FirstSyncWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SignInAnnouncementEntry
import de.felixlf.gradingscale2.feature.account.api.SignInExpiredNoticeEntry
import de.felixlf.gradingscale2.feature.account.api.SignInMethodsWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SignInWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SyncChangesWindowEntry
import de.felixlf.gradingscale2.feature.sharing.api.MySharedItemsWindowEntry
import org.koin.dsl.module

/** Fails the test as soon as anything of accounts is asked for. */
internal val accountTripwires = module {
    single<AccountService> { error("AccountService was created") }
    single<AccountDeletionServer> { error("AccountDeletionServer was asked for") }
    single<AccountShares> { error("AccountShares was asked for") }
    single<AnonymousShares> { error("AnonymousShares was asked for") }
    single<HandOverSharesUseCase> { error("HandOverSharesUseCase was asked for") }
    single<ResumeDeletionUseCase> { error("ResumeDeletionUseCase was asked for") }
    single<SignInWindowEntry> { error("SignInWindowEntry was asked for") }
    single<DeleteAccountWindowEntry> { error("DeleteAccountWindowEntry was asked for") }
    single<AccountWarningMarkEntry> { error("AccountWarningMarkEntry was asked for") }
    single<AccountSettingsRowEntry> { error("AccountSettingsRowEntry was asked for") }
    single<SignInExpiredNoticeEntry> { error("SignInExpiredNoticeEntry was asked for") }
    single<FirstSyncWindowEntry> { error("FirstSyncWindowEntry was asked for") }
    single<FirstSyncNoticeEntry> { error("FirstSyncNoticeEntry was asked for") }
    single<AccountPanelEntry> { error("AccountPanelEntry was asked for") }
    single<SignInMethodsWindowEntry> { error("SignInMethodsWindowEntry was asked for") }
    single<MySharedItemsWindowEntry> { error("MySharedItemsWindowEntry was asked for") }
    single<SyncChangesWindowEntry> { error("SyncChangesWindowEntry was asked for") }
    single<SyncNotices> { error("SyncNotices was asked for") }
    single<SignInAnnouncementEntry> { error("SignInAnnouncementEntry was asked for") }
    single<GetUnfinishedDeletionUseCase> { error("GetUnfinishedDeletionUseCase was asked for") }
    single<WatchAccountDeletedElsewhereUseCase> { error("WatchAccountDeletedElsewhereUseCase was asked for") }
    single<RubricArrivals> { error("RubricArrivals was asked for") }
    single<AccountDevices> { error("AccountDevices was asked for") }
}
