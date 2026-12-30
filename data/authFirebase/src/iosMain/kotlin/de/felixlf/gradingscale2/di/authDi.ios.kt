@file:Suppress("ktlint:standard:filename")

package de.felixlf.gradingscale2.di

import de.felixlf.gradingscale2.AuthInitializerImpl
import de.felixlf.gradingscale2.AuthTokenProviderImpl
import de.felixlf.gradingscale2.account.GitLiveAccountGateway
import de.felixlf.gradingscale2.account.SdkAccountService
import de.felixlf.gradingscale2.account.accountAuth
import de.felixlf.gradingscale2.account.accountScope
import de.felixlf.gradingscale2.account.onlyTestAccounts
import de.felixlf.gradingscale2.entities.daos.SignedInAccountDao
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.AuthInitializer
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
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
    AuthTokenProviderImpl(
        auth = Firebase.auth,
        scope = CoroutineScope(
            SupervisorJob() + Dispatchers.Default + CoroutineName("authScope"),
        ),
    )

/** No Google yet: it needs the GoogleSignIn package in the Xcode project (#102). */
private fun provideAccountService(marker: SignedInAccountDao): AccountService =
    SdkAccountService(GitLiveAccountGateway(accountAuth(), google = null, passwordRemoval = null), marker, accountScope())
        .onlyTestAccounts()

internal actual fun authPlatformModule(): Module =
    module {
        single<AuthInitializerImpl>() bind AuthInitializer::class
        single { create(::provideAuthTokenProvider) }
        single { create(::provideAccountService) }
    }
