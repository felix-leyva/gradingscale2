package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rules_accept
import de.felixlf.gradingscale2.core.ui.resources.rules_cancel
import de.felixlf.gradingscale2.core.ui.resources.rules_close
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.stringResource

/**
 * "Accept and continue" and "Cancel", placed like [ShareButtons]. Where the rules are only read ([onAccept] null) there
 * is "Close" alone.
 */
@Composable
internal fun SharingRulesButtons(
    layout: AdaptiveLayout,
    isAccepting: Boolean,
    onAccept: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val dismissText = stringResource(if (onAccept == null) Res.string.rules_close else Res.string.rules_cancel)
    val accept: @Composable (Modifier) -> Unit = { modifier ->
        if (onAccept != null) {
            Button(onClick = onAccept, enabled = !isAccepting, modifier = modifier.heightIn(min = 48.dp)) {
                Text(text = stringResource(Res.string.rules_accept), textAlign = TextAlign.Center)
            }
        }
    }
    val dismiss: @Composable (Modifier) -> Unit = { modifier ->
        TextButton(onClick = onDismiss, modifier = modifier.heightIn(min = 48.dp)) { Text(dismissText) }
    }
    when (layout) {
        AdaptiveLayout.Phone -> Column(modifier = Modifier.fillMaxWidth()) {
            accept(Modifier.fillMaxWidth())
            dismiss(Modifier.align(Alignment.CenterHorizontally))
        }
        AdaptiveLayout.Desktop -> FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        ) {
            dismiss(Modifier)
            accept(Modifier)
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun SharingRulesButtonsPreview() = AppTheme(darkTheme = false) {
    Surface { SharingRulesButtons(AdaptiveLayout.Phone, isAccepting = false, onAccept = {}, onDismiss = {}) }
}
