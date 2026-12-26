@file:Suppress("ktlint:standard:filename")

package de.felixlf.gradingscale2.di

import de.felixlf.gradingscale2.AuthInitializerImpl
import de.felixlf.gradingscale2.AuthTokenProviderImpl
import de.felixlf.gradingscale2.BuildResources
import de.felixlf.gradingscale2.account.AccountVault
import de.felixlf.gradingscale2.account.AuthRestApi
import de.felixlf.gradingscale2.account.RestAccountService
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.AnalyticsProvider
import de.felixlf.gradingscale2.entities.network.AuthInitializer
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import de.felixlf.gradingscale2.secrets.desktopAccountSecretStore
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single
import java.util.Locale
import kotlin.time.Clock

private fun provideAuthTokenProvider(authInitializer: AuthInitializer): AuthTokenProvider {
    authInitializer()
    return AuthTokenProviderImpl(
        auth = Firebase.auth,
        scope = CoroutineScope(
            SupervisorJob() + Dispatchers.Default + CoroutineName("authScope"),
        ),
    )
}

private fun provideAccountService(): AccountService = RestAccountService(
    api = AuthRestApi(OkHttp.create(), BuildResources.FIREBASE_API_KEY, Locale.getDefault().language),
    vault = AccountVault(desktopAccountSecretStore()),
    clock = Clock.System,
    io = Dispatchers.IO,
)

internal actual fun authPlatformModule(): Module =
    module {
        single<JVMAnalyticsProviderImpl>() bind AnalyticsProvider::class
        single<AuthInitializerImpl>() bind AuthInitializer::class
        single { create(::provideAuthTokenProvider) }
        single { create(::provideAccountService) }
    }

// In JVM enviroment, the analytics provider is not yet implemented
internal class JVMAnalyticsProviderImpl : AnalyticsProvider {
    override fun logEvent(
        name: String,
        params: Map<String, Any>?,
    ) {
        println("Logging event $name with params $params")
    }
}
