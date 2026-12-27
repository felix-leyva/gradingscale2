package de.felixlf.gradingscale2.features.account.delete

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_close
import de.felixlf.gradingscale2.core.ui.resources.account_delete_stopped_body
import de.felixlf.gradingscale2.core.ui.resources.account_delete_stopped_title
import de.felixlf.gradingscale2.features.account.signin.PrimaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DeletionCancelledStep(onClose: () -> Unit = {}) = StepColumn(title = stringResource(Res.string.account_delete_stopped_title)) {
    Text(text = stringResource(Res.string.account_delete_stopped_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
    PrimaryButton(text = stringResource(Res.string.account_close), isBusy = false, onClick = onClose)
}

@Preview(widthDp = 390)
@Composable
private fun DeletionCancelledStepPreview() = AppTheme(darkTheme = false) { Surface { DeletionCancelledStep() } }
