package de.felixlf.gradingscale2.features.account.delete

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.entities.features.account.delete.DeletionMessage
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.features.account.signin.FormMessage
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The answer to the last tap. One about the password stands under its field instead, where there is one. */
@Composable
internal fun DeletionAnswer(message: DeletionMessage?, hasPasswordField: Boolean = false) {
    if (message != null && !(hasPasswordField && message.isAboutPassword)) FormMessage(text = message.text(), isError = true)
}

@Preview(widthDp = 390)
@Composable
private fun DeletionAnswerPreview() = AppTheme(darkTheme = false) {
    Surface { DeletionAnswer(DeletionMessage.Failed(AccountError.Offline)) }
}
