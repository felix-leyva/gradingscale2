@file:Suppress("ktlint:standard:filename")

package de.felixlf.gradingscale2.di

import de.felixlf.gradingscale2.AuthInitializerImpl
import de.felixlf.gradingscale2.BuildResources
import de.felixlf.gradingscale2.account.AccountVault
import de.felixlf.gradingscale2.account.AuthRestApi
import de.felixlf.gradingscale2.account.RestAccountService
import de.felixlf.gradingscale2.account.browser.BrowserHandOff
import de.felixlf.gradingscale2.account.browser.DesktopBrowserOpener
import de.felixlf.gradingscale2.account.browser.signInPageAddress
import de.felixlf.gradingscale2.account.onlyTestAccounts
import de.felixlf.gradingscale2.anonymous.AnonymousVault
import de.felixlf.gradingscale2.anonymous.RestAnonymousAuth
import de.felixlf.gradingscale2.anonymous.RestAuthTokenProvider
import de.felixlf.gradingscale2.anonymous.anonymousAuthOrNull
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.AnalyticsProvider
import de.felixlf.gradingscale2.entities.network.AuthInitializer
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import de.felixlf.gradingscale2.secrets.desktopAccountSecretStore
import de.felixlf.gradingscale2.secrets.desktopSecretStore
import io.github.aakira.napier.Napier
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

private fun authRestApi() = AuthRestApi(OkHttp.create(), BuildResources.FIREBASE_API_KEY, Locale.getDefault().language)

private fun provideAuthTokenProvider(): AuthTokenProvider = RestAuthTokenProvider(
    auth = anonymousAuthOrNull(BuildResources.FIREBASE_API_KEY) {
        RestAnonymousAuth(authRestApi(), AnonymousVault(desktopSecretStore()), Clock.System, Dispatchers.IO)
    },
    scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineName("authScope")),
    log = { Napier.w(it) },
)

private fun provideAccountService(): AccountService = RestAccountService(
    api = authRestApi(),
    vault = AccountVault(desktopAccountSecretStore()),
    clock = Clock.System,
    io = Dispatchers.IO,
    browser = signInPageAddress(BuildResources.WEB_APP_URL)?.let { BrowserHandOff(it, DesktopBrowserOpener(), Dispatchers.IO) },
).onlyTestAccounts()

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
