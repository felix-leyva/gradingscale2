package de.felixlf.gradingscale2.features.sharing

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.share_country
import de.felixlf.gradingscale2.entities.features.sharing.ShareCommand
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIState
import org.jetbrains.compose.resources.stringResource

// TEMPORARY until #128's country selector is in main. Must not be merged.
@Composable
internal fun ShareCountryField(form: ShareUIState.Form, onCommand: (ShareCommand) -> Unit, modifier: Modifier = Modifier) {
    ShareTextField(
        value = form.details.country.orEmpty(),
        onValueChange = { code -> onCommand(ShareCommand.Edit { it.copy(country = code.uppercase().take(2).ifEmpty { null }) }) },
        label = stringResource(Res.string.share_country),
        enabled = !form.isSending,
        modifier = modifier,
    )
}
