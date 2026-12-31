@file:Suppress("ktlint:standard:filename")

package de.felixlf.gradingscale2.di

import android.app.Application
import android.content.Context
import de.felixlf.gradingscale2.AuthInitializerImpl
import de.felixlf.gradingscale2.AuthTokenProviderImpl
import de.felixlf.gradingscale2.account.ForegroundActivity
import de.felixlf.gradingscale2.account.GitLiveAccountGateway
import de.felixlf.gradingscale2.account.PendingGoogleAnswer
import de.felixlf.gradingscale2.account.SdkAccountService
import de.felixlf.gradingscale2.account.accountAuth
import de.felixlf.gradingscale2.account.accountScope
import de.felixlf.gradingscale2.account.googleSignInOrNull
import de.felixlf.gradingscale2.account.nativeAccountAuth
import de.felixlf.gradingscale2.account.onlyTestAccounts
import de.felixlf.gradingscale2.account.passwordRemoval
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

private fun provideForegroundActivity(context: Context): ForegroundActivity =
    ForegroundActivity().also((context.applicationContext as Application)::registerActivityLifecycleCallbacks)

private fun provideAccountService(
    context: Context,
    foreground: ForegroundActivity,
    pendingGoogleAnswer: PendingGoogleAnswer,
    marker: SignedInAccountDao,
): AccountService {
    val auth = accountAuth(context)
    val native = nativeAccountAuth()
    return SdkAccountService(
        gateway = GitLiveAccountGateway(
            auth,
            googleSignInOrNull(context, foreground, pendingGoogleAnswer, native),
            passwordRemoval(native),
        ),
        marker = marker,
        scope = accountScope(),
    ).onlyTestAccounts()
}

internal actual fun authPlatformModule(): Module =
    module {
        single<AuthInitializerImpl>() bind AuthInitializer::class
        single { create(::provideAuthTokenProvider) }
        // At start, or it would miss the first Activity
        single(createdAtStart = true) { create(::provideForegroundActivity) }
        // One for the sign-in, which waits, and for the Activity, which gets the answer
        single<PendingGoogleAnswer>()
        single { create(::provideAccountService) }
    }
