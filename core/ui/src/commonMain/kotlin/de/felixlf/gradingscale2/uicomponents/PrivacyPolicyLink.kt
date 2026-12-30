package de.felixlf.gradingscale2.uicomponents

import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.import_privacy_policy
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Google Play requires the privacy policy to be reachable inside the app, not only on the store listing. */
@Composable
fun PrivacyPolicyLink(modifier: Modifier = Modifier) {
    TextButton(onClick = rememberOpenPrivacyPolicy(), modifier = modifier) {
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
