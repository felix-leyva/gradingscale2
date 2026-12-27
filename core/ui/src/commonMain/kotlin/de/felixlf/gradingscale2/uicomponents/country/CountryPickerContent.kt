package de.felixlf.gradingscale2.uicomponents.country

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.country_field_label
import de.felixlf.gradingscale2.core.ui.resources.country_search_empty
import de.felixlf.gradingscale2.core.ui.resources.country_search_label
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/**
 * The open state of [CountrySelector]. While nothing is typed the country of the device is offered above the whole list,
 * as most teachers look for their own.
 */
@Composable
internal fun CountryPickerContent(
    query: TextFieldState,
    title: String,
    selectedCode: String?,
    deviceCode: String?,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val typed = query.text.toString()
    val countries = remember(typed) { Countries.matching(typed) }
    val suggested = deviceCode?.takeIf { typed.isBlank() }?.let(Countries::byCode)
    Column(modifier = modifier.fillMaxWidth().padding(top = 16.dp)) {
        Text(text = title, modifier = Modifier.padding(horizontal = 24.dp), style = MaterialTheme.typography.titleLarge)
        CountrySearchField(query)
        if (countries.isEmpty()) {
            Text(
                text = stringResource(Res.string.country_search_empty),
                modifier = Modifier.padding(24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
            suggested?.let { country ->
                item(key = "device") {
                    CountryRow(country, isSelected = country.code == selectedCode, onClick = { onPick(country.code) })
                    HorizontalDivider()
                }
            }
            items(countries, key = { it.code }) { country ->
                CountryRow(country, isSelected = country.code == selectedCode, onClick = { onPick(country.code) })
            }
        }
    }
}

@Composable
private fun CountrySearchField(query: TextFieldState) {
    val label = stringResource(Res.string.country_search_label)
    OutlinedTextField(
        state = query,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        lineLimits = TextFieldLineLimits.SingleLine,
    )
}

@Composable
private fun CountryPickerPreview(darkTheme: Boolean, typed: String) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        CountryPickerContent(
            query = rememberTextFieldState(typed),
            title = stringResource(Res.string.country_field_label),
            selectedCode = "DE",
            deviceCode = "DE",
            onPick = {},
        )
    }
}

@Preview(widthDp = 390, heightDp = 640)
@Composable
private fun CountryPickerLightPreview() = CountryPickerPreview(darkTheme = false, typed = "")

@Preview(widthDp = 390, heightDp = 640)
@Composable
private fun CountryPickerDarkSearchPreview() = CountryPickerPreview(darkTheme = true, typed = "ger")

@Preview(widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun CountryPickerNoMatchLargeTextPreview() = CountryPickerPreview(darkTheme = false, typed = "xyz")
