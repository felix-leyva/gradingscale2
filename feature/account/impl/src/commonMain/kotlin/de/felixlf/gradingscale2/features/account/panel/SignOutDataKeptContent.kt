package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_methods_done
import de.felixlf.gradingscale2.core.ui.resources.account_panel_kept_body
import de.felixlf.gradingscale2.core.ui.resources.account_panel_kept_title
import de.felixlf.gradingscale2.entities.features.account.panel.AccountPanelCommand
import de.felixlf.gradingscale2.features.account.signin.PrimaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Signed out, but the removal did not happen. */
@Composable
internal fun SignOutDataKeptContent(onCommand: (AccountPanelCommand) -> Unit = {}) {
    StepColumn(title = stringResource(Res.string.account_panel_kept_title)) {
        Text(stringResource(Res.string.account_panel_kept_body), style = MaterialTheme.typography.bodyMedium)
        PrimaryButton(
            text = stringResource(Res.string.account_methods_done),
            isBusy = false,
            onClick = { onCommand(AccountPanelCommand.Close) },
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun SignOutDataKeptLightPreview() = AppTheme(darkTheme = false) { Surface { SignOutDataKeptContent() } }

@Preview(widthDp = 390)
@Composable
private fun SignOutDataKeptDarkPreview() = AppTheme(darkTheme = true) { Surface { SignOutDataKeptContent() } }
