package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

/** "Share" and "Cancel", placed as in [WindowButtons]. */
@Composable
internal fun ShareButtons(
    layout: AdaptiveLayout,
    canSubmit: Boolean,
    isSending: Boolean,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
) {
    WindowButtons(layout = layout, dismissText = stringResource(Res.string.share_cancel), onDismiss = onCancel) { modifier ->
        Button(onClick = onSubmit, enabled = canSubmit, modifier = modifier) {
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
}

@Preview(widthDp = 390)
@Composable
private fun ShareButtonsPreview() = AppTheme(darkTheme = false) {
    Surface { ShareButtons(AdaptiveLayout.Phone, canSubmit = true, isSending = false, onSubmit = {}, onCancel = {}) }
}
