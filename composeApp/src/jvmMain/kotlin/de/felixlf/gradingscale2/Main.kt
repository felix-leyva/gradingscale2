package de.felixlf.gradingscale2

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import arrow.core.Either
import de.felixlf.gradingscale2.di.koinSetup
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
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
 * Firebase restores the stored user when Auth is first created, which may wait for the OS keychain: doing
 * it here keeps that wait off the Swing thread. It does not sign in. A build without google-services.json
 * fails here and starts anyway.
 */
private fun restoreSession() {
    Either.catch { KoinPlatform.getKoin().get<AuthTokenProvider>() }
        .onLeft { Napier.w("Could not restore the session: ${it::class.simpleName}") }
}
