package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_continue_email
import de.felixlf.gradingscale2.core.ui.resources.account_continue_google
import de.felixlf.gradingscale2.core.ui.resources.account_not_now
import de.felixlf.gradingscale2.core.ui.resources.account_privacy
import de.felixlf.gradingscale2.core.ui.resources.account_same_way_body
import de.felixlf.gradingscale2.core.ui.resources.account_same_way_title
import de.felixlf.gradingscale2.core.ui.resources.account_sync_body
import de.felixlf.gradingscale2.core.ui.resources.account_sync_title
import de.felixlf.gradingscale2.core.ui.resources.google_g
import de.felixlf.gradingscale2.core.ui.resources.mine_title
import de.felixlf.gradingscale2.core.ui.resources.settings_title
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.entities.features.account.signin.SignInError
import de.felixlf.gradingscale2.entities.features.account.signin.SignInStep
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.PrivacyPolicyLink
import de.felixlf.gradingscale2.uicomponents.WindowLinkRow
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The first screen: the ways to sign in, and what that means for the data. */
@Composable
internal fun ProvidersStep(
    uiState: SignInUIState,
    onCommand: (SignInCommand) -> Unit = {},
    onNotNow: () -> Unit = {},
    onSettings: () -> Unit = {},
    onMySharedItems: (() -> Unit)? = null,
) {
    StepColumn(title = stringResource(Res.string.account_sync_title)) {
        Text(text = stringResource(Res.string.account_sync_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (uiState.canUseGoogle) GoogleButton(uiState.isBusy, onCommand)
        EmailButton(uiState.isBusy, onCommand)
        uiState.error.formText()?.let { FormMessage(it, isError = true) }
        // It warns about a second way, so it makes no sense while email is the only one.
        if (uiState.canUseGoogle) {
            NoteCard(
                icon = Icons.Outlined.Key,
                title = stringResource(Res.string.account_same_way_title),
                text = stringResource(Res.string.account_same_way_body),
            )
        }
        Text(
            text = stringResource(Res.string.account_privacy),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AgeNotice()
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            PrivacyPolicyLink()
            // Sharing needs no account (v2 01).
            onMySharedItems?.let {
                LinkButton(text = stringResource(Res.string.mine_title), enabled = !uiState.isBusy, onClick = it)
            }
            WindowLinkRow(Icons.Filled.Settings, stringResource(Res.string.settings_title), enabled = !uiState.isBusy, onClick = onSettings)
            // Also while busy: the window then waits for the call by itself.
            LinkButton(text = stringResource(Res.string.account_not_now), enabled = true, onClick = onNotNow)
        }
    }
}

@Composable
private fun GoogleButton(isBusy: Boolean, onCommand: (SignInCommand) -> Unit) = SecondaryButton(
    text = stringResource(Res.string.account_continue_google),
    enabled = true,
    onClick = { onCommand(SignInCommand.ContinueWithGoogle) },
    contentColor = MaterialTheme.colorScheme.onSurface,
    icon = painterResource(Res.drawable.google_g),
    iconTint = Color.Unspecified,
    isBusy = isBusy,
)

@Composable
private fun EmailButton(isBusy: Boolean, onCommand: (SignInCommand) -> Unit) = SecondaryButton(
    text = stringResource(Res.string.account_continue_email),
    enabled = !isBusy,
    onClick = { onCommand(SignInCommand.ContinueWithEmail) },
    contentColor = MaterialTheme.colorScheme.onSurface,
    icon = rememberVectorPainter(Icons.Outlined.Email),
)

@Preview(widthDp = 390)
@Composable
private fun ProvidersStepEmailOnlyPreview() = AppTheme(darkTheme = false) {
    Surface { ProvidersStep(SignInUIState(step = SignInStep.Providers)) }
}

@Preview(widthDp = 390)
@Composable
private fun ProvidersStepGoogleBusyPreview() = AppTheme(darkTheme = false) {
    Surface { ProvidersStep(SignInUIState(step = SignInStep.Providers, canUseGoogle = true, isBusy = true)) }
}

@Preview(widthDp = 390)
@Composable
private fun ProvidersStepErrorDarkPreview() = AppTheme(darkTheme = true) {
    Surface {
        ProvidersStep(
            SignInUIState(
                step = SignInStep.Providers,
                canUseGoogle = true,
                error = SignInError.PopupBlocked,
            ),
        )
    }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun ProvidersStepSharedItemsLargeTextPreview() = AppTheme(darkTheme = false) {
    Surface { ProvidersStep(SignInUIState(step = SignInStep.Providers), onMySharedItems = {}) }
}
