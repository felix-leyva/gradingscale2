package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.share_cancel
import de.felixlf.gradingscale2.core.ui.resources.share_sending
import de.felixlf.gradingscale2.core.ui.resources.share_submit
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.stringResource

/** Stacked and full width on phones; side by side at the end of a dialog. */
@Composable
internal fun ShareButtons(
    layout: AdaptiveLayout,
    canSubmit: Boolean,
    isSending: Boolean,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
) {
    val submit: @Composable (Modifier) -> Unit = { modifier ->
        Button(onClick = onSubmit, enabled = canSubmit, modifier = modifier.heightIn(min = 48.dp)) {
            if (isSending) {
                val sending = stringResource(Res.string.share_sending)
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp).semantics { contentDescription = sending },
                    strokeWidth = 2.dp,
                )
            } else {
                Text(text = stringResource(Res.string.share_submit), textAlign = TextAlign.Center)
            }
        }
    }
    val cancel: @Composable (Modifier) -> Unit = { modifier ->
        TextButton(onClick = onCancel, modifier = modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.share_cancel)) }
    }
    when (layout) {
        AdaptiveLayout.Phone -> Column(modifier = Modifier.fillMaxWidth()) {
            submit(Modifier.fillMaxWidth())
            cancel(Modifier.align(Alignment.CenterHorizontally))
        }
        AdaptiveLayout.Desktop -> FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        ) {
            cancel(Modifier)
            submit(Modifier)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun ShareButtonsPreview() = AppTheme(darkTheme = false) {
    Surface { ShareButtons(AdaptiveLayout.Phone, canSubmit = true, isSending = false, onSubmit = {}, onCancel = {}) }
}
