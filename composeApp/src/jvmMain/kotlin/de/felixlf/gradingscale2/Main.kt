package de.felixlf.gradingscale2

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import arrow.core.Either
import de.felixlf.gradingscale2.di.koinSetup
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import gradingscale2.composeapp.generated.resources.Res
import gradingscale2.composeapp.generated.resources.ic_launcher_foreground
import io.github.aakira.napier.Napier
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.painterResource
import org.koin.java.KoinJavaComponent.inject
import org.koin.mp.KoinPlatform

fun main() {
    initJvmApp()
    application {
        val icon = painterResource(Res.drawable.ic_launcher_foreground)
        Window(
            alwaysOnTop = true,
            onCloseRequest = ::exitApplication,
            title = "Grading Scale",
            icon = icon,
        ) {
            App()
        }
    }
}

private fun initJvmApp() =
    runBlocking {
        koinSetup()
        val dbInitializer: DatabaseSchemaInitializer by inject(
            DatabaseSchemaInitializer::class.java,
        )
        dbInitializer.initSchema()
        restoreSession()
    }

/**
 * The stored anonymous session is read when its token provider is created, and the account when its service is.
 * Both may wait for the OS keychain: doing it here keeps that wait off the Swing thread. Neither signs in. A build
 * without google-services.json starts anyway and never gets an anonymous token.
 */
private fun restoreSession() {
    restoring("session") { KoinPlatform.getKoin().get<AuthTokenProvider>() }
    if (KoinPlatform.getKoin().get<AccountFeatures>().isEnabled) {
        restoring("account") { KoinPlatform.getKoin().get<AccountService>() }
    }
}

private fun restoring(what: String, restore: () -> Unit) {
    Either.catch(restore).onLeft { Napier.w("Could not restore the $what: ${it::class.simpleName}") }
}
