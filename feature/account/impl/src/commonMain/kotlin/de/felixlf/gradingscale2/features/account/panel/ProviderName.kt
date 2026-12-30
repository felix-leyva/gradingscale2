package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_method_apple
import de.felixlf.gradingscale2.core.ui.resources.account_method_google
import de.felixlf.gradingscale2.core.ui.resources.account_method_password
import de.felixlf.gradingscale2.entities.models.account.AccountProvider
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun providerName(provider: AccountProvider): String = stringResource(
    when (provider) {
        AccountProvider.Google -> Res.string.account_method_google
        AccountProvider.Apple -> Res.string.account_method_apple
        AccountProvider.Password -> Res.string.account_method_password
    },
)
