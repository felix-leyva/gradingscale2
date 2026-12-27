package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_browser_again
import de.felixlf.gradingscale2.core.ui.resources.account_browser_body
import de.felixlf.gradingscale2.core.ui.resources.account_browser_cancel
import de.felixlf.gradingscale2.core.ui.resources.account_browser_code
import de.felixlf.gradingscale2.core.ui.resources.account_browser_title
import de.felixlf.gradingscale2.entities.features.account.signin.SignInCommand
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** While Google sign-in happens in the browser (desktop): the code to compare, the page again, or give up. */
@Composable
internal fun BrowserWaitStep(code: String, onCommand: (SignInCommand) -> Unit = {}) {
    StepColumn(title = stringResource(Res.string.account_browser_title), icon = Icons.Outlined.Sync) {
        Text(text = stringResource(Res.string.account_browser_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
        CodeCard(code)
        LinkButton(
            text = stringResource(Res.string.account_browser_again),
            enabled = true,
            onClick = { onCommand(SignInCommand.OpenBrowserAgain) },
        )
        LinkButton(
            text = stringResource(Res.string.account_browser_cancel),
            enabled = true,
            onClick = { onCommand(SignInCommand.CancelBrowserSignIn) },
            modifier = Modifier.align(Alignment.End),
        )
    }
}

/** Read as one, "Code 47 82". The code moves below its label when large text leaves no room beside it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CodeCard(code: String) = OutlinedCard(
    modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = stringResource(Res.string.account_browser_code), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = code, style = MaterialTheme.typography.headlineMedium, letterSpacing = 3.sp)
    }
}

@Preview(widthDp = 390)
@Composable
private fun BrowserWaitStepPreview() = AppTheme(darkTheme = false) {
    Surface { BrowserWaitStep(code = "47 82") }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun BrowserWaitStepLargeTextDarkPreview() = AppTheme(darkTheme = true) {
    Surface { BrowserWaitStep(code = "47 82") }
}
