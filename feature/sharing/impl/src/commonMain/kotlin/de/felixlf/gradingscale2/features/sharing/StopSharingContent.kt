package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.mine_stop_body_rubric
import de.felixlf.gradingscale2.core.ui.resources.mine_stop_body_scale
import de.felixlf.gradingscale2.core.ui.resources.mine_stop_confirm
import de.felixlf.gradingscale2.core.ui.resources.mine_stop_title
import de.felixlf.gradingscale2.core.ui.resources.mine_stopping
import de.felixlf.gradingscale2.core.ui.resources.share_cancel
import de.felixlf.gradingscale2.entities.features.sharing.MySharedCommand
import de.felixlf.gradingscale2.entities.sharing.OwnShare
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The question before a copy is taken offline (board 33). */
@Composable
internal fun StopSharingContent(
    share: OwnShare,
    isStopping: Boolean,
    error: SharingError?,
    onCommand: (MySharedCommand) -> Unit = {},
) {
    ShareColumn(title = stringResource(Res.string.mine_stop_title, share.name)) {
        val body = if (share.type == SharedType.Rubrics) Res.string.mine_stop_body_rubric else Res.string.mine_stop_body_scale
        Text(text = stringResource(body), style = MaterialTheme.typography.bodyMedium)
        error?.let {
            Text(
                text = stopErrorOf(it),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        StopButton(isStopping = isStopping, onClick = { onCommand(MySharedCommand.ConfirmStop) })
        TextButton(
            onClick = { onCommand(MySharedCommand.CancelStop) },
            enabled = !isStopping,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(stringResource(Res.string.share_cancel))
        }
    }
}

@Composable
private fun StopButton(isStopping: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = !isStopping, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        if (isStopping) {
            val stopping = stringResource(Res.string.mine_stopping)
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp).semantics { contentDescription = stopping },
                strokeWidth = 2.dp,
            )
        } else {
            Text(text = stringResource(Res.string.mine_stop_confirm), textAlign = TextAlign.Center)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun StopSharingPreview() = AppTheme(darkTheme = false) {
    Surface { StopSharingContent(MySharedPreviewData.waiting, isStopping = false, error = null) }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun StopSharingFailedPreview() = AppTheme(darkTheme = true) {
    Surface { StopSharingContent(MySharedPreviewData.waiting, isStopping = false, error = SharingError.Rejected) }
}
