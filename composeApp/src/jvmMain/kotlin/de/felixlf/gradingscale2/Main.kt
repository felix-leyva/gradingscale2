package de.felixlf.gradingscale2

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import de.felixlf.gradingscale2.di.koinSetup
import de.felixlf.gradingscale2.entities.models.account.BrowserSignIn
import de.felixlf.gradingscale2.entities.network.AccountService
import de.felixlf.gradingscale2.entities.network.AuthTokenProvider
import de.felixlf.gradingscale2.entities.release.AccountFeatures
import gradingscale2.composeapp.generated.resources.Res
import gradingscale2.composeapp.generated.resources.ic_launcher_foreground
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.painterResource
import org.koin.java.KoinJavaComponent.inject
import org.koin.mp.KoinPlatform

fun main() {
    initJvmApp()
    val browserSignIn = browserSignIn()
    application {
        val signInInBrowser by browserSignIn.collectAsState()
        val icon = painterResource(Res.drawable.ic_launcher_foreground)
        Window(
            // Off while the teacher signs in in the browser, which the window would cover.
            alwaysOnTop = signInInBrowser == null,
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

/** With the switch off no account service is made, so there is nothing to wait for. */
private fun browserSignIn(): StateFlow<BrowserSignIn?> = KoinPlatform.getKoin().run {
    if (get<AccountFeatures>().isEnabled) get<AccountService>().browserSignIn else MutableStateFlow(null)
}

private fun restoreSession() = restoreStoredIdentities(
    features = KoinPlatform.getKoin().get(),
    session = { KoinPlatform.getKoin().get<AuthTokenProvider>() },
    account = { KoinPlatform.getKoin().get<AccountService>() },
)
