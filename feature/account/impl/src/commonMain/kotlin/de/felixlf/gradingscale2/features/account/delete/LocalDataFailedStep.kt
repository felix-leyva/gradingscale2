package de.felixlf.gradingscale2.features.account.delete

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_done_title
import de.felixlf.gradingscale2.core.ui.resources.account_delete_earlier_title
import de.felixlf.gradingscale2.core.ui.resources.account_delete_failed_keep
import de.felixlf.gradingscale2.core.ui.resources.account_delete_failed_remove
import de.felixlf.gradingscale2.core.ui.resources.account_delete_local_keep
import de.felixlf.gradingscale2.core.ui.resources.account_delete_try_again
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountCommand
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountStep
import de.felixlf.gradingscale2.features.account.signin.SecondaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LocalDataFailedStep(
    step: DeleteAccountStep.LocalDataFailed,
    isBusy: Boolean,
    isEarlierAccount: Boolean = false,
    onCommand: (DeleteAccountCommand) -> Unit = {},
) = StepColumn(
    title = stringResource(if (isEarlierAccount) Res.string.account_delete_earlier_title else Res.string.account_delete_done_title),
) {
    val explanation = if (step.removes) Res.string.account_delete_failed_remove else Res.string.account_delete_failed_keep
    Text(text = stringResource(explanation), color = MaterialTheme.colorScheme.error)
    val again = if (step.removes) DeleteAccountCommand.RemoveLocalData else DeleteAccountCommand.KeepLocalData
    SecondaryButton(
        text = stringResource(Res.string.account_delete_try_again),
        enabled = true,
        isBusy = isBusy,
        onClick = { onCommand(again) },
    )
    if (step.removes) {
        CenteredLink(
            text = stringResource(Res.string.account_delete_local_keep),
            enabled = !isBusy,
            onClick = { onCommand(DeleteAccountCommand.KeepLocalData) },
        )
    }
}

@Preview(widthDp = 390)
@Composable
private fun LocalDataFailedStepPreview() = AppTheme(darkTheme = false) {
    Surface { LocalDataFailedStep(DeleteAccountStep.LocalDataFailed(removes = true), isBusy = false) }
}
