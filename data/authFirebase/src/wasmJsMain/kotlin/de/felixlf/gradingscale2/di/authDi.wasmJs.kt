@file:Suppress("ktlint:standard:filename")

package de.felixlf.gradingscale2.di

import de.felixlf.gradingscale2.AuthInitializerImpl
import de.felixlf.gradingscale2.JSAuthTokenProviderImpl
import de.felixlf.gradingscale2.account.ACCOUNT_APP_NAME
import de.felixlf.gradingscale2.account.JsAccountGateway
import de.felixlf.gradingscale2.account.SdkAccountService
import de.felixlf.gradingscale2.account.accountJsAuth
import de.felixlf.gradingscale2.account.accountScope
import de.felixlf.gradingscale2.account.onlyTestAccounts
import de.felixlf.gradingscale2.entities.daos.SignedInAccountDao
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.AuthInitializer
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

private fun provideAuthTokenProvider(): AuthTokenProvider =
    JSAuthTokenProviderImpl(
        scope = CoroutineScope(
            SupervisorJob() + Dispatchers.Default + CoroutineName("authScope"),
        ),
    )

private fun provideAccountService(marker: SignedInAccountDao): AccountService =
    SdkAccountService(JsAccountGateway(accountJsAuth(ACCOUNT_APP_NAME)), marker, accountScope()).onlyTestAccounts()

internal actual fun authPlatformModule(): Module =
    module {
        single<AuthInitializerImpl>() bind AuthInitializer::class
        single { create(::provideAuthTokenProvider) }
        single { create(::provideAccountService) }
    }
