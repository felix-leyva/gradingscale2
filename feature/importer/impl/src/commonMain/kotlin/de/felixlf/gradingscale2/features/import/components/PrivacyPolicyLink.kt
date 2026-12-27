package de.felixlf.gradingscale2.features.import.components

import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.tooling.preview.Preview
import arrow.core.Either
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.import_privacy_policy
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The page registered for the Play listing: change both together. */
internal const val PRIVACY_POLICY_URL = "https://docs.google.com/document/d/1r_90vOw0WLOEutsSwYxe2cukSGP8iGjisfmhQCghCHo"

/** Google Play requires the privacy policy to be reachable inside the app, not only on the store listing. */
@Composable
internal fun PrivacyPolicyLink(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    TextButton(
        // A device with nothing to open a link with throws; the tap then does nothing instead of crashing.
        onClick = { Either.catch { uriHandler.openUri(PRIVACY_POLICY_URL) } },
        modifier = modifier,
    ) {
        Text(stringResource(Res.string.import_privacy_policy))
    }
}

@Preview
@Composable
private fun PrivacyPolicyLinkPreview() = AppTheme {
    Surface {
        PrivacyPolicyLink()
    }
}
