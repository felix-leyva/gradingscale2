package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_continue_apple
import de.felixlf.gradingscale2.core.ui.resources.account_continue_email
import de.felixlf.gradingscale2.core.ui.resources.account_continue_google
import de.felixlf.gradingscale2.core.ui.resources.account_not_now
import de.felixlf.gradingscale2.core.ui.resources.account_privacy
import de.felixlf.gradingscale2.core.ui.resources.account_same_way_body
import de.felixlf.gradingscale2.core.ui.resources.account_same_way_title
import de.felixlf.gradingscale2.core.ui.resources.account_sync_body
import de.felixlf.gradingscale2.core.ui.resources.account_sync_title
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import de.felixlf.gradingscale2.theme.AppTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/** The first screen: the ways to sign in, and what that means for the data. */
@Composable
internal fun ProvidersStep(
    socialProviders: ImmutableList<AccountProvider>,
    onCommand: (SignInCommand) -> Unit = {},
    onProvider: (AccountProvider) -> Unit = {},
    onNotNow: () -> Unit = {},
) {
    StepColumn(title = stringResource(Res.string.account_sync_title)) {
        Text(text = stringResource(Res.string.account_sync_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
        ProviderButtons(socialProviders, onCommand, onProvider)
        // It warns about Apple, so it makes no sense while email is the only way.
        if (socialProviders.isNotEmpty()) {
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
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            LinkButton(text = stringResource(Res.string.account_not_now), enabled = true, onClick = onNotNow)
        }
    }
}

@Composable
private fun ProviderButtons(
    socialProviders: ImmutableList<AccountProvider>,
    onCommand: (SignInCommand) -> Unit,
    onProvider: (AccountProvider) -> Unit,
) {
    socialProviders.forEach { provider ->
        val label = when (provider) {
            AccountProvider.Google -> Res.string.account_continue_google
            AccountProvider.Apple -> Res.string.account_continue_apple
            AccountProvider.Password -> null
        }
        label?.let {
            SecondaryButton(
                text = stringResource(it),
                enabled = true,
                onClick = { onProvider(provider) },
                contentColor = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
    SecondaryButton(
        text = stringResource(Res.string.account_continue_email),
        enabled = true,
        onClick = { onCommand(SignInCommand.ContinueWithEmail) },
        contentColor = MaterialTheme.colorScheme.onSurface,
        icon = Icons.Outlined.Email,
    )
}

@Preview(widthDp = 390)
@Composable
private fun ProvidersStepEmailOnlyPreview() = AppTheme(darkTheme = false) {
    Surface { ProvidersStep(socialProviders = persistentListOf()) }
}

@Preview(widthDp = 390)
@Composable
private fun ProvidersStepAllDarkPreview() = AppTheme(darkTheme = true) {
    Surface { ProvidersStep(socialProviders = persistentListOf(AccountProvider.Google, AccountProvider.Apple)) }
}
