package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_finish_button
import de.felixlf.gradingscale2.core.ui.resources.account_deletion_notice_body
import de.felixlf.gradingscale2.core.ui.resources.account_deletion_notice_title
import de.felixlf.gradingscale2.core.ui.resources.account_expired_body
import de.felixlf.gradingscale2.core.ui.resources.account_expired_body_waiting
import de.felixlf.gradingscale2.core.ui.resources.account_expired_title
import de.felixlf.gradingscale2.core.ui.resources.account_offline_label
import de.felixlf.gradingscale2.core.ui.resources.account_panel_email_body
import de.felixlf.gradingscale2.core.ui.resources.account_panel_email_title
import de.felixlf.gradingscale2.core.ui.resources.account_panel_not_started_body
import de.felixlf.gradingscale2.core.ui.resources.account_panel_not_started_title
import de.felixlf.gradingscale2.core.ui.resources.account_panel_offline_body
import de.felixlf.gradingscale2.core.ui.resources.account_panel_offline_body_waiting
import de.felixlf.gradingscale2.core.ui.resources.account_panel_paused_body
import de.felixlf.gradingscale2.core.ui.resources.account_panel_paused_title
import de.felixlf.gradingscale2.core.ui.resources.account_panel_synced_body
import de.felixlf.gradingscale2.core.ui.resources.account_panel_synced_body_unknown
import de.felixlf.gradingscale2.core.ui.resources.account_panel_synced_title
import de.felixlf.gradingscale2.core.ui.resources.account_panel_syncing
import de.felixlf.gradingscale2.core.ui.resources.account_panel_terms_body
import de.felixlf.gradingscale2.core.ui.resources.account_panel_terms_button
import de.felixlf.gradingscale2.core.ui.resources.account_sign_in_again
import de.felixlf.gradingscale2.core.ui.resources.account_sync_update_body
import de.felixlf.gradingscale2.core.ui.resources.account_sync_update_body_waiting
import de.felixlf.gradingscale2.core.ui.resources.account_sync_update_button
import de.felixlf.gradingscale2.core.ui.resources.account_sync_update_title
import de.felixlf.gradingscale2.core.ui.resources.account_syncing_label
import de.felixlf.gradingscale2.entities.features.account.panel.PanelStateCard
import de.felixlf.gradingscale2.features.account.common.agoText
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.minutes

@Composable
internal fun PanelStateCardView(card: PanelStateCard, links: PanelLinks = PanelLinks()) = when (card) {
    is PanelStateCard.Synced -> PanelCard(
        icon = Icons.Outlined.CloudDone,
        title = stringResource(Res.string.account_panel_synced_title),
        body = card.lastSyncedAgo?.let { stringResource(Res.string.account_panel_synced_body, agoText(it)) }
            ?: stringResource(Res.string.account_panel_synced_body_unknown),
    )
    is PanelStateCard.Syncing -> PanelCard(
        icon = Icons.Outlined.Sync,
        title = stringResource(Res.string.account_syncing_label),
        body = card.waitingChanges.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.account_panel_syncing, it, it) },
    )
    is PanelStateCard.Offline -> PanelCard(
        icon = Icons.Outlined.CloudOff,
        title = stringResource(Res.string.account_offline_label),
        body = waitingText(card.waitingChanges, Res.plurals.account_panel_offline_body_waiting, Res.string.account_panel_offline_body),
        tone = PanelCardTone.Attention,
    )
    PanelStateCard.Paused -> PanelCard(
        icon = Icons.Outlined.PauseCircle,
        title = stringResource(Res.string.account_panel_paused_title),
        body = stringResource(Res.string.account_panel_paused_body),
    )
    PanelStateCard.NotStarted -> PanelCard(
        icon = Icons.Outlined.PauseCircle,
        title = stringResource(Res.string.account_panel_not_started_title),
        body = stringResource(Res.string.account_panel_not_started_body),
    )
    PanelStateCard.TermsNotAccepted -> PanelCard(
        icon = Icons.Outlined.PauseCircle,
        title = stringResource(Res.string.account_panel_not_started_title),
        body = stringResource(Res.string.account_panel_terms_body),
        tone = PanelCardTone.Attention,
        action = stringResource(Res.string.account_panel_terms_button),
        onAction = links.onReadTerms,
    )
    PanelStateCard.EmailNotConfirmed -> PanelCard(
        icon = Icons.Outlined.ErrorOutline,
        title = stringResource(Res.string.account_panel_email_title),
        body = stringResource(Res.string.account_panel_email_body),
        tone = PanelCardTone.Problem,
    )
    is PanelStateCard.Expired -> PanelCard(
        icon = Icons.Outlined.ErrorOutline,
        title = stringResource(Res.string.account_expired_title),
        body = waitingText(card.waitingChanges, Res.plurals.account_expired_body_waiting, Res.string.account_expired_body),
        tone = PanelCardTone.Problem,
        action = stringResource(Res.string.account_sign_in_again),
        onAction = links.onSignInAgain,
    )
    is PanelStateCard.UpdateNeeded -> PanelCard(
        icon = Icons.Outlined.ErrorOutline,
        title = stringResource(Res.string.account_sync_update_title),
        body = waitingText(card.waitingChanges, Res.plurals.account_sync_update_body_waiting, Res.string.account_sync_update_body),
        tone = PanelCardTone.Problem,
        action = links.onUpdate?.let { stringResource(Res.string.account_sync_update_button) },
        onAction = { links.onUpdate?.invoke() },
    )
    PanelStateCard.DeletionOpen -> PanelCard(
        icon = Icons.Outlined.ErrorOutline,
        title = stringResource(Res.string.account_deletion_notice_title),
        body = stringResource(Res.string.account_deletion_notice_body),
        tone = PanelCardTone.Problem,
        action = stringResource(Res.string.account_delete_finish_button),
        onAction = links.onDeleteAccount,
    )
}

/** Says how many changes wait, if any do. */
@Composable
private fun waitingText(waiting: Int, counted: PluralStringResource, none: StringResource): String =
    if (waiting > 0) pluralStringResource(counted, waiting, waiting) else stringResource(none)

@Composable
private fun PanelStateCardPreview(darkTheme: Boolean, card: PanelStateCard) = AppTheme(darkTheme = darkTheme) {
    Surface { PanelStateCardView(card, PanelLinks(onUpdate = {})) }
}

@Preview(widthDp = 390)
@Composable
private fun PanelSyncedCardPreview() = PanelStateCardPreview(darkTheme = false, PanelStateCard.Synced(1.minutes))

@Preview(widthDp = 390)
@Composable
private fun PanelOfflineCardDarkPreview() = PanelStateCardPreview(darkTheme = true, PanelStateCard.Offline(5))

@Preview(widthDp = 390)
@Composable
private fun PanelTermsCardPreview() = PanelStateCardPreview(darkTheme = false, PanelStateCard.TermsNotAccepted)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun PanelUpdateCardLargeTextPreview() = PanelStateCardPreview(darkTheme = false, PanelStateCard.UpdateNeeded(4))
