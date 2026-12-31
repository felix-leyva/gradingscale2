package de.felixlf.gradingscale2.feature.account.di

import de.felixlf.gradingscale2.entities.features.account.common.DeletionFakes
import de.felixlf.gradingscale2.entities.features.account.common.FakeAccountService
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountUIModel
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelUIModel
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIModel
import de.felixlf.gradingscale2.entities.features.account.status.AccountStatusUIModel
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesUIModel
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.account.api.AccountPanelEntry
import de.felixlf.gradingscale2.feature.account.api.AccountSettingsRowEntry
import de.felixlf.gradingscale2.feature.account.api.AccountWarningMarkEntry
import de.felixlf.gradingscale2.feature.account.api.DeleteAccountWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SignInAnnouncementEntry
import de.felixlf.gradingscale2.feature.account.api.SignInExpiredNoticeEntry
import de.felixlf.gradingscale2.feature.account.api.SignInMethodsWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SignInWindowEntry
import de.felixlf.gradingscale2.feature.account.api.SyncChangesWindowEntry
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertNotSame

/** The production module with a fake account: every UIModel and entry resolves (construction only). */
class AccountFeatureModuleTest {
    @Test
    fun koinGraph_resolvesUIModelsAndEntries() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val fakes = module {
            single<DispatcherProvider> {
                object : DispatcherProvider {
                    override val main: CoroutineDispatcher = dispatcher
                    override val immediate: CoroutineDispatcher = dispatcher
                    override val io: CoroutineDispatcher = dispatcher
                }
            }
            single<AccountService> { FakeAccountService() }
        }
        val koin = koinApplication {
            modules(accountFeatureModule, fakes, deletionFakesModule(DeletionFakes(FakeAccountService())), syncFakesModule())
        }.koin

        koin.get<SignInWindowEntry>()
        koin.get<AccountPanelEntry>()
        koin.get<SignInMethodsWindowEntry>()
        koin.get<AccountPanelUIModel>().scope.cancel()
        koin.get<DeleteAccountWindowEntry>()
        koin.get<AccountWarningMarkEntry>()
        koin.get<AccountSettingsRowEntry>()
        koin.get<SignInExpiredNoticeEntry>()
        koin.get<SyncChangesWindowEntry>()
        koin.get<SignInAnnouncementEntry>()
        val syncChanges = koin.get<SyncChangesUIModel>()
        val first = koin.get<SignInUIModel>()
        val second = koin.get<SignInUIModel>()
        assertNotSame(first, second)
        val status = koin.get<AccountStatusUIModel>()
        val deletion = koin.get<DeleteAccountUIModel>()
        listOf(first.scope, second.scope, status.scope, deletion.scope, syncChanges.scope).forEach { it.cancel() }
    }
}
