package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_panel_look
import de.felixlf.gradingscale2.core.ui.resources.account_panel_look_body
import de.felixlf.gradingscale2.core.ui.resources.account_panel_look_body_other_device
import de.felixlf.gradingscale2.core.ui.resources.account_panel_look_synced_title
import de.felixlf.gradingscale2.core.ui.resources.account_panel_look_title
import de.felixlf.gradingscale2.entities.features.account.panel.PanelLookCard
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Leads to "What sync changed" (v2 13). */
@Composable
internal fun PanelLookCardView(card: PanelLookCard, onLook: () -> Unit = {}) {
    val title = if (card.saysSynced) Res.plurals.account_panel_look_synced_title else Res.plurals.account_panel_look_title
    val body = if (card.isAboutOtherDevice) {
        Res.string.account_panel_look_body_other_device
    } else {
        Res.string.account_panel_look_body
    }
    PanelCard(
        icon = Icons.Outlined.ErrorOutline,
        title = pluralStringResource(title, card.count, card.count),
        body = stringResource(body),
        tone = PanelCardTone.Attention,
        action = stringResource(Res.string.account_panel_look),
        onAction = onLook,
    )
}

@Preview(widthDp = 390)
@Composable
private fun PanelLookCardPreview() = AppTheme(darkTheme = false) {
    Surface { PanelLookCardView(PanelLookCard(count = 4, saysSynced = true, isAboutOtherDevice = true)) }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun PanelLookCardDarkPreview() = AppTheme(darkTheme = true) {
    Surface { PanelLookCardView(PanelLookCard(count = 1, saysSynced = false, isAboutOtherDevice = false)) }
}
