@file:Suppress("ktlint:standard:filename")

package de.felixlf.gradingscale2

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import arrow.core.Either
import de.felixlf.gradingscale2.di.koinSetup
import de.felixlf.gradingscale2.startup.StartupStatus
import de.felixlf.gradingscale2.startup.StartupStatusContent
import de.felixlf.gradingscale2.startup.WebStartup
import de.felixlf.gradingscale2.theme.AppTheme
import io.github.aakira.napier.Napier
import kotlinx.browser.document

/**
 * Main entry point for the WasmJS application
 * Uses ComposeViewport like the working project
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    document.title = appTitle()
    val isStarted = Either.catch { koinSetup() }
        .onLeft { Napier.e { "The app could not start: ${it::class.simpleName}" } }
        .isRight()
    ComposeViewport(document.body!!) {
        LaunchedEffect(Unit) { keepKeysReachingCompose() }
        if (isStarted) WebStartup() else AppTheme { StartupStatusContent(StartupStatus.OpenFailed) }
    }
}
