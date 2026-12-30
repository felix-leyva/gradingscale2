package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_age
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Stands on every step where a new account can begin (#135); the privacy policy is linked there too. */
@Composable
internal fun AgeNotice() = Text(
    text = stringResource(Res.string.account_age),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Preview(widthDp = 390)
@Composable
private fun AgeNoticePreview() = AppTheme(darkTheme = false) {
    Surface { AgeNotice() }
}
