package de.felixlf.gradingscale2.feature.account.di

import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIModel
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIModelImpl
import de.felixlf.gradingscale2.entities.features.account.status.AccountStatusUIModel
import de.felixlf.gradingscale2.entities.features.account.status.AccountStatusUIModelImpl
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import de.felixlf.gradingscale2.feature.account.api.AccountButtonEntry
import de.felixlf.gradingscale2.feature.account.api.AccountRailItemEntry
import de.felixlf.gradingscale2.feature.account.api.SignInExpiredNoticeEntry
import de.felixlf.gradingscale2.feature.account.api.SignInWindowEntry
import de.felixlf.gradingscale2.features.account.signin.SignInViewModel
import de.felixlf.gradingscale2.features.account.signin.SignInWindow
import de.felixlf.gradingscale2.features.account.status.AccountButton
import de.felixlf.gradingscale2.features.account.status.AccountRailButton
import de.felixlf.gradingscale2.features.account.status.AccountStatusViewModel
import de.felixlf.gradingscale2.features.account.status.ExpiredNotice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.factory
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

/**
 * Account screens (#103). Needs an [AccountService] from the platform. Part of every build, also of those with the release
 * switch off, so nothing here may be created at start.
 */
val accountFeatureModule = module {
    factory { create(::provideSignInUIModel) } bind SignInUIModel::class
    factory { create(::provideAccountStatusUIModel) } bind AccountStatusUIModel::class
    viewModel<SignInViewModel>()
    viewModel<AccountStatusViewModel>()
    single<SignInWindowEntry> { SignInWindowEntry { onDismiss -> SignInWindow(onDismiss = onDismiss) } }
    single<AccountButtonEntry> {
        AccountButtonEntry { modifier, onClick -> AccountButton(modifier = modifier, onClick = onClick) }
    }
    single<AccountRailItemEntry> {
        AccountRailItemEntry { modifier, showLabel, onClick ->
            AccountRailButton(modifier = modifier, showLabel = showLabel, onClick = onClick)
        }
    }
    single<SignInExpiredNoticeEntry> {
        SignInExpiredNoticeEntry { modifier, onSignInAgain ->
            ExpiredNotice(modifier = modifier, onSignInAgain = onSignInAgain)
        }
    }
}

/** Each UIModel owns a main-immediate scope that its ViewModel cancels. */
private fun uiModelScope(
    dispatcherProvider: DispatcherProvider,
): CoroutineScope = CoroutineScope(dispatcherProvider.immediate + SupervisorJob())

private fun provideSignInUIModel(
    dispatcherProvider: DispatcherProvider,
    accountService: AccountService,
): SignInUIModelImpl = SignInUIModelImpl(scope = uiModelScope(dispatcherProvider), accountService = accountService)

private fun provideAccountStatusUIModel(
    dispatcherProvider: DispatcherProvider,
    accountService: AccountService,
): AccountStatusUIModelImpl =
    AccountStatusUIModelImpl(scope = uiModelScope(dispatcherProvider), accountService = accountService)
