package de.felixlf.gradingscale2.features.account.methods

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_methods_body
import de.felixlf.gradingscale2.core.ui.resources.account_methods_done
import de.felixlf.gradingscale2.core.ui.resources.account_methods_last
import de.felixlf.gradingscale2.core.ui.resources.account_methods_title
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsCommand
import de.felixlf.gradingscale2.entities.features.account.methods.SignInMethodsUIState
import de.felixlf.gradingscale2.features.account.signin.FormMessage
import de.felixlf.gradingscale2.features.account.signin.SecondaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The ways of the account (v2 07). */
@Composable
internal fun MethodListStep(uiState: SignInMethodsUIState, onCommand: (SignInMethodsCommand) -> Unit = {}, onDone: () -> Unit = {}) {
    StepColumn(title = stringResource(Res.string.account_methods_title)) {
        Text(text = stringResource(Res.string.account_methods_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Above the list: with large text the end of the sheet is off the screen.
        uiState.notice?.let { FormMessage(it.text(), isError = false) }
        uiState.error?.let { FormMessage(it.text(), isError = true) }
        uiState.rows.forEach { row -> MethodCard(row, isBusy = uiState.isBusy, onCommand) }
        Text(
            text = stringResource(Res.string.account_methods_last),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Also while busy: the window then waits for the call by itself.
        SecondaryButton(text = stringResource(Res.string.account_methods_done), enabled = true, onClick = onDone)
    }
}

@Preview(widthDp = 390)
@Composable
private fun MethodListStepPreview() = AppTheme(darkTheme = false) {
    Surface { MethodListStep(previewMethods) }
}

@Preview(widthDp = 390)
@Composable
private fun MethodListStepBothDarkPreview() = AppTheme(darkTheme = true) {
    Surface { MethodListStep(previewBothMethods) }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun MethodListStepLargeTextPreview() = AppTheme(darkTheme = false) {
    Surface { MethodListStep(previewBothMethods) }
}
