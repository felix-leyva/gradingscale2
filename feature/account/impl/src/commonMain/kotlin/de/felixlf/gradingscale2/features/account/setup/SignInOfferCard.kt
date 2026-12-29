package de.felixlf.gradingscale2.features.account.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.first_sync_offer_body
import de.felixlf.gradingscale2.core.ui.resources.first_sync_offer_sign_in
import de.felixlf.gradingscale2.core.ui.resources.first_sync_offer_title
import de.felixlf.gradingscale2.features.account.signin.LinkButton
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** For a new device, which starts empty (v2 11). */
@Composable
internal fun SignInOfferCard(onSignIn: () -> Unit = {}) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier.widthIn(max = CARD_MAX_WIDTH).fillMaxWidth().padding(16.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.CloudDownload, contentDescription = null)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(Res.string.first_sync_offer_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(text = stringResource(Res.string.first_sync_offer_body), style = MaterialTheme.typography.bodyMedium)
                    LinkButton(
                        text = stringResource(Res.string.first_sync_offer_sign_in),
                        enabled = true,
                        onClick = onSignIn,
                        modifier = Modifier.align(Alignment.End),
                    )
                }
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun SignInOfferCardPreview() = AppTheme(darkTheme = false) { Surface { SignInOfferCard() } }
