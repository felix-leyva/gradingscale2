package de.felixlf.gradingscale2.features.account.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_label
import de.felixlf.gradingscale2.core.ui.resources.account_panel_forgets_sign_in
import de.felixlf.gradingscale2.entities.features.account.panel.PanelAccount
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.screenreader.screenReaderTitle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PanelHeader(account: PanelAccount) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            PanelAvatar(account.initial)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    // An expired sign-in can have lost the address.
                    text = account.email ?: stringResource(Res.string.account_label),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.screenReaderTitle(),
                )
                account.provider?.let {
                    Text(
                        text = providerName(it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (account.forgetsSignIn) {
            Text(
                text = stringResource(Res.string.account_panel_forgets_sign_in),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Says nothing the address beside it does not say. */
@Composable
private fun PanelAvatar(initial: String?) {
    Surface(
        modifier = Modifier.size(48.dp).clearAndSetSemantics {},
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (initial == null) {
                Icon(Icons.Outlined.Person, contentDescription = null)
            } else {
                // The circle does not grow with the font setting, so the letter must not either.
                val fixedSize = with(LocalDensity.current) { 20.dp.toSp() }
                Text(text = initial, style = MaterialTheme.typography.titleLarge, fontSize = fixedSize, lineHeight = fixedSize)
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun PanelHeaderPreview() = AppTheme(darkTheme = false) {
    Surface { PanelHeader(previewPanelAccount()) }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun PanelHeaderForgetsDarkPreview() = AppTheme(darkTheme = true) {
    Surface { PanelHeader(previewPanelAccount(forgetsSignIn = true)) }
}
