package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_keep_title
import de.felixlf.gradingscale2.core.ui.resources.account_panel_sign_out_calculator
import de.felixlf.gradingscale2.core.ui.resources.account_panel_sign_out_keep_body
import de.felixlf.gradingscale2.core.ui.resources.account_panel_sign_out_remove_body
import de.felixlf.gradingscale2.core.ui.resources.account_panel_sign_out_remove_title
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.RadioCard
import org.jetbrains.compose.resources.stringResource

/** Keep or remove the data. The calculator is named first, because it is lost whatever the server has. */
@Composable
internal fun SignOutDataChoice(removes: Boolean, enabled: Boolean, onChoose: (removes: Boolean) -> Unit) {
    Text(stringResource(Res.string.account_panel_sign_out_calculator), style = MaterialTheme.typography.bodyMedium)
    Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RadioCard(
            title = stringResource(Res.string.account_delete_keep_title),
            subtitle = stringResource(Res.string.account_panel_sign_out_keep_body),
            isSelected = !removes,
            enabled = enabled,
            onSelect = { onChoose(false) },
        )
        RadioCard(
            title = stringResource(Res.string.account_panel_sign_out_remove_title),
            subtitle = stringResource(Res.string.account_panel_sign_out_remove_body),
            isSelected = removes,
            enabled = enabled,
            onSelect = { onChoose(true) },
        )
    }
}

@Composable
private fun SignOutDataChoicePreview(darkTheme: Boolean, removes: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface { StepColumn(title = "Title") { SignOutDataChoice(removes, enabled = true, onChoose = {}) } }
}

@Preview(widthDp = 390)
@Composable
private fun SignOutDataChoiceKeepPreview() = SignOutDataChoicePreview(darkTheme = false, removes = false)

@Preview(widthDp = 390)
@Composable
private fun SignOutDataChoiceRemoveDarkPreview() = SignOutDataChoicePreview(darkTheme = true, removes = true)
