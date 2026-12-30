package de.felixlf.gradingscale2.features.account.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.first_sync_asked_again
import de.felixlf.gradingscale2.core.ui.resources.first_sync_continue
import de.felixlf.gradingscale2.core.ui.resources.first_sync_go_back_body
import de.felixlf.gradingscale2.core.ui.resources.first_sync_go_back_title
import de.felixlf.gradingscale2.core.ui.resources.first_sync_other_body
import de.felixlf.gradingscale2.core.ui.resources.first_sync_other_owner
import de.felixlf.gradingscale2.core.ui.resources.first_sync_other_signed_in
import de.felixlf.gradingscale2.core.ui.resources.first_sync_other_title
import de.felixlf.gradingscale2.core.ui.resources.first_sync_replace_body
import de.felixlf.gradingscale2.core.ui.resources.first_sync_replace_title
import de.felixlf.gradingscale2.core.ui.resources.first_sync_sign_out_failed
import de.felixlf.gradingscale2.core.ui.resources.first_sync_unsent_body
import de.felixlf.gradingscale2.core.ui.resources.first_sync_unsent_title
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncCommand
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncStep
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncUIState
import de.felixlf.gradingscale2.features.account.signin.FormMessage
import de.felixlf.gradingscale2.features.account.signin.NoteCard
import de.felixlf.gradingscale2.features.account.signin.PrimaryButton
import de.felixlf.gradingscale2.features.account.signin.StepColumn
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.RadioCard
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The data here is another account's (v2 08). Going back is preselected, so that nothing is lost by a quick tap. */
@Composable
internal fun OtherAccountStep(
    step: FirstSyncStep.OtherAccount,
    uiState: FirstSyncUIState,
    onCommand: (FirstSyncCommand) -> Unit = {},
) = StepColumn(title = stringResource(Res.string.first_sync_other_title)) {
    if (step.isAskedAgain) FormMessage(text = stringResource(Res.string.first_sync_asked_again), isError = false)
    Addresses(owner = step.question.ownerEmail, signedIn = step.question.signedInEmail)
    val unsent = step.question.unsentChanges
    if (unsent > 0) {
        NoteCard(
            icon = Icons.Outlined.CloudOff,
            title = pluralStringResource(Res.plurals.first_sync_unsent_title, unsent, unsent),
            text = stringResource(Res.string.first_sync_unsent_body),
        )
    }
    Column(modifier = Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RadioCard(
            title = stringResource(Res.string.first_sync_go_back_title),
            subtitle = stringResource(Res.string.first_sync_go_back_body),
            isSelected = !step.replaces,
            onSelect = { onCommand(FirstSyncCommand.ChooseReplace(false)) },
            enabled = !uiState.isBusy,
        )
        RadioCard(
            title = stringResource(Res.string.first_sync_replace_title),
            subtitle = stringResource(Res.string.first_sync_replace_body),
            isSelected = step.replaces,
            onSelect = { onCommand(FirstSyncCommand.ChooseReplace(true)) },
            enabled = !uiState.isBusy,
        )
    }
    if (uiState.hasSignOutFailed) FormMessage(text = stringResource(Res.string.first_sync_sign_out_failed), isError = true)
    PrimaryButton(text = stringResource(Res.string.first_sync_continue), isBusy = uiState.isBusy) {
        onCommand(FirstSyncCommand.Continue)
    }
}

/** Both addresses in bold where the account has one. */
@Composable
private fun Addresses(owner: String?, signedIn: String?) {
    val body = stringResource(
        Res.string.first_sync_other_body,
        owner ?: stringResource(Res.string.first_sync_other_owner),
        signedIn ?: stringResource(Res.string.first_sync_other_signed_in),
    )
    Text(
        text = buildAnnotatedString {
            append(body)
            listOfNotNull(owner, signedIn).forEach { address ->
                val start = body.indexOf(address)
                if (start >= 0) addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, start + address.length)
            }
        },
    )
}

@Preview(widthDp = 390)
@Composable
private fun OtherAccountStepPreview() = AppTheme(darkTheme = false) {
    Surface { OtherAccountStep(previewOtherAccount, FirstSyncUIState()) }
}

@Preview(widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun OtherAccountStepLargeFontDarkPreview() = AppTheme(darkTheme = true) {
    Surface { OtherAccountStep(previewOtherAccount.copy(replaces = true), FirstSyncUIState(isBusy = true)) }
}
