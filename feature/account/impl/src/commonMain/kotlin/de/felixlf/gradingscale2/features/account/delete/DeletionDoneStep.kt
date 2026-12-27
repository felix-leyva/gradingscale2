package de.felixlf.gradingscale2.features.account.delete

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_close
import de.felixlf.gradingscale2.core.ui.resources.account_delete_done_kept
import de.felixlf.gradingscale2.core.ui.resources.account_delete_done_removed
import de.felixlf.gradingscale2.core.ui.resources.account_delete_done_title
import de.felixlf.gradingscale2.core.ui.resources.account_delete_entry
import de.felixlf.gradingscale2.core.ui.resources.account_delete_local_done_kept_title
import de.felixlf.gradingscale2.core.ui.resources.account_delete_local_done_removed_body
import de.felixlf.gradingscale2.core.ui.resources.account_delete_local_done_removed_title
import de.felixlf.gradingscale2.core.ui.resources.account_delete_other_data
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountStep
import de.felixlf.gradingscale2.entities.features.account.delete.LocalDataEnd
import de.felixlf.gradingscale2.entities.features.account.delete.OtherSession
import de.felixlf.gradingscale2.features.account.signin.PrimaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The end. Only right after the deletion it says so: later another account may be signed in. The deletion of that one is
 * offered, not opened, because the teacher can also have come from the notice.
 */
@Composable
internal fun DeletionDoneStep(
    step: DeleteAccountStep.Done,
    otherSession: OtherSession? = null,
    onDeleteSignedIn: () -> Unit = {},
    onClose: () -> Unit = {},
) = StepColumn(title = stringResource(step.title())) {
    // It can be the data of who is signed in now, so it is not called that of another account.
    val body = step.body().takeUnless { step.data == LocalDataEnd.OtherAccounts && otherSession != null }
    body?.let { Text(text = stringResource(it), color = MaterialTheme.colorScheme.onSurfaceVariant) }
    PrimaryButton(text = stringResource(Res.string.account_close), isBusy = false, onClick = onClose)
    if (otherSession == OtherSession.SignedIn) {
        CenteredLink(text = stringResource(Res.string.account_delete_entry), enabled = true, onClick = onDeleteSignedIn)
    }
}

private fun DeleteAccountStep.Done.title(): StringResource = when {
    isAccountDeletedNow -> Res.string.account_delete_done_title
    data == LocalDataEnd.Removed -> Res.string.account_delete_local_done_removed_title
    else -> Res.string.account_delete_local_done_kept_title
}

private fun DeleteAccountStep.Done.body(): StringResource? = when (data) {
    LocalDataEnd.OtherAccounts -> Res.string.account_delete_other_data
    LocalDataEnd.Kept -> Res.string.account_delete_done_kept.takeIf { isAccountDeletedNow }
    LocalDataEnd.Removed ->
        if (isAccountDeletedNow) Res.string.account_delete_done_removed else Res.string.account_delete_local_done_removed_body
}

@Preview(widthDp = 390)
@Composable
private fun DeletionDoneStepPreview() = AppTheme(darkTheme = false) {
    Surface { DeletionDoneStep(DeleteAccountStep.Done(LocalDataEnd.Removed, isAccountDeletedNow = true)) }
}

@Preview(widthDp = 390)
@Composable
private fun DeletionDoneStepLaterDarkPreview() = AppTheme(darkTheme = true) {
    Surface { DeletionDoneStep(DeleteAccountStep.Done(LocalDataEnd.Kept, isAccountDeletedNow = false)) }
}

@Preview(widthDp = 390)
@Composable
private fun DeletionDoneStepEarlierAccountPreview() = AppTheme(darkTheme = false) {
    Surface { DeletionDoneStep(DeleteAccountStep.Done(LocalDataEnd.Removed, isAccountDeletedNow = false), OtherSession.SignedIn) }
}
