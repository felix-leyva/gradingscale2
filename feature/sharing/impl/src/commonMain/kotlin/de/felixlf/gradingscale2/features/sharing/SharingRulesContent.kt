package de.felixlf.gradingscale2.features.sharing

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rules_changed
import de.felixlf.gradingscale2.core.ui.resources.rules_not_saved
import de.felixlf.gradingscale2.core.ui.resources.rules_title
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.screenreader.screenReaderTitle
import org.jetbrains.compose.resources.stringResource

/**
 * The body of the sharing rules, to accept them or, with [onAccept] null, only to read them. It scrolls as a whole.
 * TalkBack reads the title when it appears, in a window of its own as before the share form (#294).
 */
@Composable
internal fun SharingRulesContent(
    layout: AdaptiveLayout,
    onDismiss: () -> Unit,
    onAccept: (() -> Unit)?,
    hasChanged: Boolean = false,
    isAccepting: Boolean = false,
    hasFailed: Boolean = false,
) {
    ShareColumn(title = stringResource(Res.string.rules_title), titleModifier = Modifier.screenReaderTitle()) {
        if (hasChanged) {
            ShareCard(
                icon = Icons.Outlined.Info,
                text = stringResource(Res.string.rules_changed),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        SharingRulesList()
        SharingTermsLink(SharingTermsPart.Rules)
        if (hasFailed) {
            Text(
                text = stringResource(Res.string.rules_not_saved),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        SharingRulesButtons(layout = layout, isAccepting = isAccepting, onAccept = onAccept, onDismiss = onDismiss)
    }
}

@Preview(widthDp = 390, heightDp = 780)
@Composable
private fun SharingRulesContentPreview() = AppTheme(darkTheme = false) {
    Surface { SharingRulesContent(AdaptiveLayout.Phone, onDismiss = {}, onAccept = {}) }
}

@Preview(widthDp = 390, heightDp = 780)
@Composable
private fun SharingRulesChangedPreview() = AppTheme(darkTheme = true) {
    Surface { SharingRulesContent(AdaptiveLayout.Phone, onDismiss = {}, onAccept = {}, hasChanged = true) }
}

@Preview(widthDp = 560)
@Composable
private fun SharingRulesReadingPreview() = AppTheme(darkTheme = false) {
    Surface { SharingRulesContent(AdaptiveLayout.Desktop, onDismiss = {}, onAccept = null) }
}
