package de.felixlf.gradingscale2.features.account.delete

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_shares
import de.felixlf.gradingscale2.core.ui.resources.account_delete_shares_hint
import de.felixlf.gradingscale2.core.ui.resources.account_delete_shares_unknown
import de.felixlf.gradingscale2.core.ui.resources.account_delete_shares_unknown_hint
import de.felixlf.gradingscale2.entities.features.account.delete.DeleteAccountCommand
import de.felixlf.gradingscale2.entities.features.account.delete.SharesOffer
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.CheckboxRow
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Whether the shared items go with the account (v2 09). Without an [offer] there is nothing to ask. */
@Composable
internal fun StopSharingChoice(offer: SharesOffer?, enabled: Boolean, onCommand: (DeleteAccountCommand) -> Unit = {}) {
    if (offer == null) return
    val count = offer.shown?.size
    CheckboxRow(
        title = count?.let { pluralStringResource(Res.plurals.account_delete_shares, it, it) }
            ?: stringResource(Res.string.account_delete_shares_unknown),
        hint = stringResource(
            if (count == null) Res.string.account_delete_shares_unknown_hint else Res.string.account_delete_shares_hint,
        ),
        checked = offer.stops,
        enabled = enabled,
        onCheckedChange = { onCommand(DeleteAccountCommand.ChooseShares(it)) },
    )
}

@Preview(widthDp = 390)
@Composable
private fun StopSharingChoicePreview() = AppTheme(darkTheme = false) {
    Surface { StopSharingChoice(previewShares, enabled = true) }
}

@Preview(widthDp = 390)
@Composable
private fun StopSharingChoiceUnknownDarkPreview() = AppTheme(darkTheme = true) {
    Surface { StopSharingChoice(SharesOffer(shown = null, stops = false), enabled = true) }
}
