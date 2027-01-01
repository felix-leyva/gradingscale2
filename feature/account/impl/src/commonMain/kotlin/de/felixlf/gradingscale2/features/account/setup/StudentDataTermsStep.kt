package de.felixlf.gradingscale2.features.account.setup

import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_not_now
import de.felixlf.gradingscale2.core.ui.resources.first_sync_asked_again
import de.felixlf.gradingscale2.core.ui.resources.first_sync_terms_accept
import de.felixlf.gradingscale2.core.ui.resources.first_sync_terms_body
import de.felixlf.gradingscale2.core.ui.resources.first_sync_terms_title
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncCommand
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncStep
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncUIState
import de.felixlf.gradingscale2.features.account.common.StudentDataTermsLink
import de.felixlf.gradingscale2.features.account.delete.CenteredLink
import de.felixlf.gradingscale2.features.account.signin.FormMessage
import de.felixlf.gradingscale2.features.account.signin.PrimaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** Nothing is synchronised before the teacher accepts the terms for students' data (#476). The button says what it does. */
@Composable
internal fun StudentDataTermsStep(
    step: FirstSyncStep.StudentDataTerms,
    uiState: FirstSyncUIState,
    onCommand: (FirstSyncCommand) -> Unit = {},
) = StepColumn(title = stringResource(Res.string.first_sync_terms_title)) {
    if (step.isAskedAgain) FormMessage(text = stringResource(Res.string.first_sync_asked_again), isError = false)
    Text(text = stringResource(Res.string.first_sync_terms_body))
    StudentDataTermsLink()
    PrimaryButton(text = stringResource(Res.string.first_sync_terms_accept), isBusy = uiState.isBusy) {
        onCommand(FirstSyncCommand.Continue)
    }
    CenteredLink(text = stringResource(Res.string.account_not_now), enabled = !uiState.isBusy) {
        onCommand(FirstSyncCommand.NotNow)
    }
}

@Preview(widthDp = 390)
@Composable
private fun StudentDataTermsStepPreview() = AppTheme(darkTheme = false) {
    Surface { StudentDataTermsStep(previewStudentDataTerms, FirstSyncUIState()) }
}

@Preview(widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun StudentDataTermsStepLargeFontDarkPreview() = AppTheme(darkTheme = true) {
    Surface { StudentDataTermsStep(previewStudentDataTerms.copy(isAskedAgain = true), FirstSyncUIState(isBusy = true)) }
}
