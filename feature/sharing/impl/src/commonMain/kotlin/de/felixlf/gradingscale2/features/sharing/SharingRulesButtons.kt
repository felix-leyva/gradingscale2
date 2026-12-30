package de.felixlf.gradingscale2.features.sharing

import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rules_accept
import de.felixlf.gradingscale2.core.ui.resources.rules_cancel
import de.felixlf.gradingscale2.core.ui.resources.rules_close
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import org.jetbrains.compose.resources.stringResource

/**
 * "Accept and continue" and "Cancel", placed as in [WindowButtons]. Where the rules are only read ([onAccept] null) there
 * is "Close" alone.
 */
@Composable
internal fun SharingRulesButtons(
    layout: AdaptiveLayout,
    isAccepting: Boolean,
    onAccept: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val accept: (@Composable (Modifier) -> Unit)? = onAccept?.let { { modifier -> AcceptButton(it, !isAccepting, modifier) } }
    WindowButtons(
        layout = layout,
        dismissText = stringResource(if (onAccept == null) Res.string.rules_close else Res.string.rules_cancel),
        onDismiss = onDismiss,
        action = accept,
    )
}

@Composable
private fun AcceptButton(onClick: () -> Unit, enabled: Boolean, modifier: Modifier) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier) {
        Text(text = stringResource(Res.string.rules_accept), textAlign = TextAlign.Center)
    }
}

@Preview(widthDp = 390)
@Composable
private fun SharingRulesButtonsPreview() = AppTheme(darkTheme = false) {
    Surface { SharingRulesButtons(AdaptiveLayout.Phone, isAccepting = false, onAccept = {}, onDismiss = {}) }
}
