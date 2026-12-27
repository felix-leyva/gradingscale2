package de.felixlf.gradingscale2.uicomponents.country

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.country_field_label
import de.felixlf.gradingscale2.core.ui.resources.country_field_missing
import de.felixlf.gradingscale2.core.ui.resources.country_field_placeholder
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

private const val DISABLED_ALPHA = 0.38f

/**
 * The closed state of [CountrySelector]: label above an outlined box, like the labelled text fields. The label is part
 * of the clickable node, so a screen reader names the field together with its value.
 */
@Composable
internal fun CountryField(
    selectedCode: String?,
    label: String,
    errorText: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().semantics {
            role = Role.DropdownList
            errorText?.let { error(it) }
        },
        color = Color.Transparent,
    ) {
        // Dimmed like the disabled text fields beside it.
        Column(
            modifier = Modifier.alpha(if (enabled) 1f else DISABLED_ALPHA),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            CountryBox(selectedCode = selectedCode, isError = errorText != null)
            errorText?.let {
                Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun CountryBox(selectedCode: String?, isError: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = OutlinedTextFieldDefaults.shape,
        border = BorderStroke(1.dp, if (isError) colors.error else colors.outline),
        color = Color.Transparent,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                // A code from a newer list is still shown, so that the field never looks empty while it has a value.
                text = selectedCode?.let { Countries.byCode(it)?.name ?: it }
                    ?: stringResource(Res.string.country_field_placeholder),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                color = if (selectedCode == null) colors.onSurfaceVariant else colors.onSurface,
            )
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun CountryFieldPreview(darkTheme: Boolean, selectedCode: String?, errorText: String? = null) =
    AppTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            CountryField(
                selectedCode = selectedCode,
                label = stringResource(Res.string.country_field_label),
                errorText = errorText,
                onClick = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }

@Preview(widthDp = 390)
@Composable
private fun CountryFieldLightPreview() = CountryFieldPreview(darkTheme = false, selectedCode = "DE")

@Preview(widthDp = 390)
@Composable
private fun CountryFieldDarkPreview() = CountryFieldPreview(darkTheme = true, selectedCode = null)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun CountryFieldMissingLargeTextPreview() = CountryFieldPreview(
    darkTheme = false,
    selectedCode = null,
    errorText = stringResource(Res.string.country_field_missing),
)
