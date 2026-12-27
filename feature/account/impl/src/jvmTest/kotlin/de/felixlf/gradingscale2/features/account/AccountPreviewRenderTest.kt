package de.felixlf.gradingscale2.features.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.account.signin.ConfirmationMail
import de.felixlf.gradingscale2.entities.features.account.signin.SignInError
import de.felixlf.gradingscale2.entities.features.account.signin.SignInNotice
import de.felixlf.gradingscale2.entities.features.account.signin.SignInStep
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIState
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.features.account.signin.SignInContent
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.tools.preview.PreviewRenderScope
import de.felixlf.gradingscale2.uicomponents.account.AccountAvatarButton
import de.felixlf.gradingscale2.uicomponents.account.AccountIndicator
import de.felixlf.gradingscale2.uicomponents.account.AccountRailItem
import de.felixlf.gradingscale2.uicomponents.account.SignInExpiredNotice
import de.felixlf.gradingscale2.uicomponents.export.LocalExportDataAction
import kotlin.test.Test

/** PNGs of every account screen; renders only when PREVIEW_OUTPUT_DIR is set. */
class AccountPreviewRenderTest {
    private val address = "felix@example.com"
    private val withGoogle = SignInUIState(step = SignInStep.Providers, canUseGoogle = true)

    private val states = mapOf(
        "01-providers" to SignInUIState(step = SignInStep.Providers),
        "01-google" to withGoogle,
        "01-google-busy" to withGoogle.copy(isBusy = true),
        "01-google-popup-blocked" to withGoogle.copy(error = SignInError.PopupBlocked),
        "01-google-other-sign-in" to withGoogle.copy(error = SignInError.EmailHasOtherSignIn(address)),
        "01-google-offline" to withGoogle.copy(error = SignInError.Account(AccountError.Offline)),
        "34-browser-wait" to withGoogle.copy(isBusy = true, browserCode = "47 82"),
        "02-email-google" to SignInUIState(step = SignInStep.EmailSignIn, email = address, canUseGoogle = true),
        "03-create-in-use-google" to SignInUIState(
            step = SignInStep.CreateAccount,
            email = address,
            error = SignInError.Account(AccountError.EmailInUse),
            canUseGoogle = true,
        ),
        "02-email" to SignInUIState(step = SignInStep.EmailSignIn, email = address),
        "02-email-wrong-password" to SignInUIState(
            step = SignInStep.EmailSignIn,
            email = address,
            error = SignInError.Account(AccountError.WrongCredentials),
        ),
        "03-create" to SignInUIState(step = SignInStep.CreateAccount, email = address),
        "03-create-busy" to SignInUIState(step = SignInStep.CreateAccount, email = address, isBusy = true),
        "04-inbox-sent" to SignInUIState(step = SignInStep.CheckInbox(ConfirmationMail.Sent), email = address),
        "04-inbox-not-sent" to SignInUIState(
            step = SignInStep.CheckInbox(ConfirmationMail.NotSent),
            email = address,
            error = SignInError.Account(AccountError.Offline),
        ),
        "04-inbox-not-confirmed" to SignInUIState(
            step = SignInStep.CheckInbox(ConfirmationMail.Earlier),
            email = address,
            notice = SignInNotice.NotConfirmedYet,
        ),
        "05-forgot" to SignInUIState(step = SignInStep.ForgotPassword, email = address),
        "06-reset-sent" to SignInUIState(step = SignInStep.ResetSent, email = address),
        "07-signed-in" to SignInUIState(step = SignInStep.SignedIn, email = address),
    )

    @Test
    fun renderScreens() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "account") {
            states.forEach { (name, state) ->
                listOf(false, true).forEach { dark ->
                    val theme = if (dark) "dark" else "light"
                    render(phone("phone-$name-$theme.png")) { Phone(dark, state) }
                    render(desktop("desktop-$name-$theme.png")) { Desktop(dark, state) }
                }
            }
            renderExtremes()
        }
    }

    private fun PreviewRenderScope.renderExtremes() {
        listOf(
            "34-browser-wait",
            "01-google",
            "01-google-other-sign-in",
            "01-google-popup-blocked",
            "02-email-google",
            "02-email-wrong-password",
            "03-create",
            "03-create-in-use-google",
            "04-inbox-not-confirmed",
        ).forEach { name ->
            val state = states.getValue(name)
            render(phone("small-320-$name.png").copy(widthDp = 320, heightDp = 640)) { Phone(false, state) }
            render(phone("font200-$name.png").copy(fontScale = 2f)) { Phone(false, state) }
        }
    }

    /** The app offers its export here, the other renders show the windows without it. */
    @Test
    fun renderExportEntries() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "account") {
            listOf("01-google", "07-signed-in").forEach { name ->
                val state = states.getValue(name)
                listOf(false, true).forEach { dark ->
                    val theme = if (dark) "dark" else "light"
                    render(phone("phone-$name-export-$theme.png")) { WithExport { Phone(dark, state) } }
                    render(desktop("desktop-$name-export-$theme.png")) { WithExport { Desktop(dark, state) } }
                }
                render(phone("small-320-font200-$name-export.png").copy(widthDp = 320, heightDp = 1400, fontScale = 2f)) {
                    WithExport { Phone(false, state) }
                }
            }
        }
    }

    @Test
    fun renderEntryPoints() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "account") {
            listOf(false, true).forEach { dark ->
                val theme = if (dark) "dark" else "light"
                render(phone("entry-points-$theme.png").copy(heightDp = 560)) { EntryPoints(dark) }
                render(phone("entry-points-font200-$theme.png").copy(heightDp = 760, fontScale = 2f)) { EntryPoints(dark) }
            }
        }
    }

    private fun phone(filename: String) = PreviewRenderConfig(filename, widthDp = 390, heightDp = 844, density = 1.5f)

    private fun desktop(filename: String) = PreviewRenderConfig(filename, widthDp = 1000, heightDp = 760, density = 1f)

    @Composable
    private fun WithExport(content: @Composable () -> Unit) =
        CompositionLocalProvider(LocalExportDataAction provides {}, content = content)

    /** The sheet by hand: windows do not render headlessly. */
    @Composable
    private fun Phone(dark: Boolean, state: SignInUIState) = AppTheme(dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(top = 24.dp),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    SignInContent(uiState = state, password = TextFieldState())
                }
            }
        }
    }

    @Composable
    private fun Desktop(dark: Boolean, state: SignInUIState) = AppTheme(dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.widthIn(max = 440.dp).padding(24.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    SignInContent(uiState = state, password = TextFieldState("secret123"))
                }
            }
        }
    }

    @Composable
    private fun EntryPoints(dark: Boolean) = AppTheme(dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                AccountIndicator.entries.forEach { indicator ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(indicator.name, modifier = Modifier.width(96.dp))
                        AccountAvatarButton(indicator, initial = "F", onClick = {})
                        Rail(width = 60, indicator = indicator, showLabel = false)
                        Rail(width = 80, indicator = indicator, showLabel = true)
                    }
                }
                SignInExpiredNotice(onSignInAgain = {})
            }
        }
    }

    @Composable
    private fun Rail(width: Int, indicator: AccountIndicator, showLabel: Boolean) {
        Surface(modifier = Modifier.width(width.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            AccountRailItem(indicator, initial = "F", showLabel = showLabel, onClick = {})
        }
    }
}
