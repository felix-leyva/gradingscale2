package de.felixlf.gradingscale2.features.account.status

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_data_left_notice_body
import de.felixlf.gradingscale2.core.ui.resources.account_data_left_notice_button
import de.felixlf.gradingscale2.core.ui.resources.account_data_left_notice_title
import de.felixlf.gradingscale2.core.ui.resources.account_delete_finish_button
import de.felixlf.gradingscale2.core.ui.resources.account_deletion_notice_body
import de.felixlf.gradingscale2.core.ui.resources.account_deletion_notice_title
import de.felixlf.gradingscale2.entities.features.account.status.DeletionNotice
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.account.AccountNotice
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DeletionOpenNotice(notice: DeletionNotice, onFinishDeletion: () -> Unit, modifier: Modifier = Modifier) = when (notice) {
    DeletionNotice.AccountNotDeleted -> AccountNotice(
        title = stringResource(Res.string.account_deletion_notice_title),
        body = stringResource(Res.string.account_deletion_notice_body),
        action = stringResource(Res.string.account_delete_finish_button),
        onAction = onFinishDeletion,
        modifier = modifier,
    )
    DeletionNotice.DataLeft -> AccountNotice(
        title = stringResource(Res.string.account_data_left_notice_title),
        body = stringResource(Res.string.account_data_left_notice_body),
        action = stringResource(Res.string.account_data_left_notice_button),
        onAction = onFinishDeletion,
        modifier = modifier,
    )
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun DeletionOpenNoticePreview() = AppTheme(darkTheme = false) {
    Surface { DeletionOpenNotice(DeletionNotice.AccountNotDeleted, onFinishDeletion = {}, modifier = Modifier.padding(16.dp)) }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun DeletionOpenNoticeDataLeftDarkPreview() = AppTheme(darkTheme = true) {
    Surface { DeletionOpenNotice(DeletionNotice.DataLeft, onFinishDeletion = {}, modifier = Modifier.padding(16.dp)) }
}
