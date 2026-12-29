package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.country_field_missing
import de.felixlf.gradingscale2.core.ui.resources.share_city
import de.felixlf.gradingscale2.core.ui.resources.share_city_placeholder
import de.felixlf.gradingscale2.core.ui.resources.share_country
import de.felixlf.gradingscale2.core.ui.resources.share_include_descriptors
import de.felixlf.gradingscale2.core.ui.resources.share_include_descriptors_hint
import de.felixlf.gradingscale2.core.ui.resources.share_name
import de.felixlf.gradingscale2.core.ui.resources.share_shared_by
import de.felixlf.gradingscale2.core.ui.resources.share_shared_by_placeholder
import de.felixlf.gradingscale2.core.ui.resources.share_subject
import de.felixlf.gradingscale2.entities.features.sharing.ShareCommand
import de.felixlf.gradingscale2.entities.features.sharing.ShareDetails
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIState
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.CheckboxRow
import de.felixlf.gradingscale2.uicomponents.country.CountrySelector
import org.jetbrains.compose.resources.stringResource

/** Country and city share a line when both still have this much room at the font size in use. */
private val HALF_FIELD_MIN_WIDTH = 140.dp

/** What the teacher can say about the share. */
@Composable
internal fun ShareFields(
    form: ShareUIState.Form,
    onCommand: (ShareCommand) -> Unit = {},
) {
    val details = form.details
    val edit: ((ShareDetails) -> ShareDetails) -> Unit = { onCommand(ShareCommand.Edit(it)) }
    val halfWidth = HALF_FIELD_MIN_WIDTH * LocalDensity.current.fontScale.coerceAtLeast(1f)
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ShareTextField(
            value = details.name,
            onValueChange = { name -> edit { it.copy(name = name) } },
            label = stringResource(Res.string.share_name),
            enabled = !form.isSending,
            errorText = nameErrorOf(form.error),
        )
        // The width is what FlowRow plans the line with; without it a text field asks for more than half a phone.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val halfLine = Modifier.weight(1f).width(halfWidth)
            CountrySelector(
                selectedCode = details.country,
                onSelectCountry = { code -> edit { it.copy(country = code) } },
                label = stringResource(Res.string.share_country),
                modifier = halfLine,
                enabled = !form.isSending,
                errorText = if (details.country == null) stringResource(Res.string.country_field_missing) else null,
            )
            ShareTextField(
                value = details.city,
                onValueChange = { city -> edit { it.copy(city = city) } },
                label = stringResource(Res.string.share_city),
                enabled = !form.isSending,
                placeholder = stringResource(Res.string.share_city_placeholder),
                errorText = cityErrorOf(form.error),
                modifier = halfLine,
            )
        }
        if (form.isRubric) {
            ShareTextField(
                value = details.subject,
                onValueChange = { subject -> edit { it.copy(subject = subject) } },
                label = stringResource(Res.string.share_subject),
                enabled = !form.isSending,
                errorText = subjectErrorOf(form.error),
            )
        }
        ShareTextField(
            value = details.sharedBy,
            onValueChange = { sharedBy -> edit { it.copy(sharedBy = sharedBy) } },
            label = stringResource(Res.string.share_shared_by),
            enabled = !form.isSending,
            placeholder = stringResource(Res.string.share_shared_by_placeholder),
            errorText = sharedByErrorOf(form.error),
        )
        if (form.hasDescriptors) {
            CheckboxRow(
                title = stringResource(Res.string.share_include_descriptors),
                hint = stringResource(Res.string.share_include_descriptors_hint),
                checked = details.includeDescriptors,
                enabled = !form.isSending,
                onCheckedChange = { include -> edit { it.copy(includeDescriptors = include) } },
            )
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun ShareFieldsPreview() = AppTheme(darkTheme = false) {
    Surface { ShareFields(form = SharePreviewData.rubricForm()) }
}
