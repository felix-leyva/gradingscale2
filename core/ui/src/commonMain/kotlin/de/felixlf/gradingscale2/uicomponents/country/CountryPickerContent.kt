package de.felixlf.gradingscale2.uicomponents.country

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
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
import de.felixlf.gradingscale2.uicomponents.adaptive.KeyboardRoom
import de.felixlf.gradingscale2.uicomponents.adaptive.currentKeyboardRoom
import de.felixlf.gradingscale2.uicomponents.adaptive.keepAboveKeyboard
import org.jetbrains.compose.resources.stringResource

/**
 * The open state of [CountrySelector]. While nothing is typed, the chosen country and the one of the device are offered
 * above the others, so neither has to be searched. In a low window with the keyboard open the title gives way.
 */
@Composable
internal fun CountryPickerContent(
    query: TextFieldState,
    title: String,
    selectedCode: String?,
    deviceCode: String?,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    room: KeyboardRoom = currentKeyboardRoom(),
) {
    val typed = query.text.toString()
    val catalog = localizedCountries()
    val suggested = remember(catalog, typed, selectedCode, deviceCode) {
        catalog.suggested(typed, selectedCode, deviceCode)
    }
    val countries = remember(catalog, typed, suggested) { catalog.matching(typed).filterNot { it in suggested } }
    val isFull = room == KeyboardRoom.Full
    Column(modifier = modifier.fillMaxWidth().padding(top = if (isFull) 16.dp else 0.dp)) {
        if (isFull) {
            Text(text = title, modifier = Modifier.padding(horizontal = 24.dp), style = MaterialTheme.typography.titleLarge)
        }
        CountrySearchField(query, modifier = Modifier.padding(horizontal = 24.dp, vertical = if (isFull) 12.dp else 4.dp))
        if (countries.isEmpty() && suggested.isEmpty()) {
            Text(
                text = stringResource(Res.string.country_search_empty),
                modifier = Modifier.padding(horizontal = 24.dp, vertical = if (isFull) 24.dp else 4.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        CountryList(typed, suggested, countries, selectedCode, onPick, modifier = Modifier.weight(1f, fill = false))
    }
}

private fun CountryCatalog.suggested(typed: String, selectedCode: String?, deviceCode: String?): List<CountryOption> =
    if (typed.isBlank()) listOfNotNull(selectedCode, deviceCode).distinct().mapNotNull(::byCode) else emptyList()

@Composable
private fun CountrySearchField(query: TextFieldState, modifier: Modifier = Modifier) {
    val label = stringResource(Res.string.country_search_label)
    OutlinedTextField(
        state = query,
        modifier = modifier.fillMaxWidth().keepAboveKeyboard(),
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

@Preview(widthDp = 640, heightDp = 136, fontScale = 2f)
@Composable
private fun CountryPickerLowWithKeyboardPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        CountryPickerContent(
            query = rememberTextFieldState("ger"),
            title = stringResource(Res.string.country_field_label),
            selectedCode = null,
            deviceCode = null,
            onPick = {},
            room = KeyboardRoom.FieldOnly,
        )
    }
}
