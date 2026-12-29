package de.felixlf.gradingscale2.features.account.methods

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_methods_back
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsCommand
import de.felixlf.gradingscale2.features.account.signin.LinkButton
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Leaves a step without changing anything. */
@Composable
internal fun BackLink(isBusy: Boolean, onCommand: (SignInMethodsCommand) -> Unit = {}) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        LinkButton(
            text = stringResource(Res.string.account_methods_back),
            enabled = !isBusy,
            onClick = { onCommand(SignInMethodsCommand.BackToList) },
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun BackLinkPreview() = AppTheme(darkTheme = false) { Surface { BackLink(isBusy = false) } }
