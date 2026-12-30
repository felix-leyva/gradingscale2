package de.felixlf.gradingscale2.features.account.signin

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_label
import de.felixlf.gradingscale2.core.ui.resources.account_methods_done
import de.felixlf.gradingscale2.core.ui.resources.account_signed_in_as
import de.felixlf.gradingscale2.entities.features.account.signin.SignInNotice
import de.felixlf.gradingscale2.entities.features.account.signin.SignInStep
import de.felixlf.gradingscale2.entities.features.account.signin.SignInUIState
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * What a sign-in has to say before its window goes, for example that another Google account was chosen. Everything about the
 * account itself is in the panel (#121).
 */
@Composable
internal fun SignedInStep(uiState: SignInUIState, onDone: () -> Unit = {}) {
    StepColumn(title = stringResource(Res.string.account_label)) {
        // Not every provider tells the address.
        if (uiState.email.isNotEmpty()) {
            TextWithAddress(sentence = stringResource(Res.string.account_signed_in_as, uiState.email), address = uiState.email)
        }
        uiState.notice?.let { FormMessage(it.text(), isError = false) }
        SecondaryButton(text = stringResource(Res.string.account_methods_done), enabled = true, onClick = onDone)
    }
}

@Preview(widthDp = 390)
@Composable
private fun SignedInStepPreview() = AppTheme(darkTheme = false) {
    Surface { SignedInStep(SignInUIState(step = SignInStep.SignedIn, email = "felix@example.com")) }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun SignedInStepOtherAccountDarkPreview() = AppTheme(darkTheme = true) {
    Surface {
        SignedInStep(
            SignInUIState(
                step = SignInStep.SignedIn,
                email = "other@example.com",
                notice = SignInNotice.OtherAccount("felix@example.com"),
            ),
        )
    }
}
