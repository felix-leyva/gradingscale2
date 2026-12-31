package de.felixlf.gradingscale2.uicomponents.country

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.theme.AppTheme

/** The [suggested] countries, a line, then the [countries]. */
@Composable
internal fun CountryList(
    typed: String,
    suggested: List<CountryOption>,
    countries: List<CountryOption>,
    selectedCode: String?,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    // A lazy list stays at the row it shows, which after typing is somewhere below the best matches.
    LaunchedEffect(typed) { listState.scrollToItem(0) }
    LazyColumn(state = listState, modifier = modifier) {
        items(suggested, key = { it.code }) { country ->
            CountryRow(country, isSelected = country.code == selectedCode, onClick = { onPick(country.code) })
        }
        if (suggested.isNotEmpty()) item(key = "divider") { HorizontalDivider() }
        items(countries, key = { it.code }) { country ->
            CountryRow(country, isSelected = country.code == selectedCode, onClick = { onPick(country.code) })
        }
    }
}

@Preview(widthDp = 390, heightDp = 320)
@Composable
private fun CountryListPreview() = AppTheme(darkTheme = false) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        val countries = localizedCountries()
        CountryList(
            typed = "",
            suggested = listOfNotNull(countries.byCode("ES"), countries.byCode("DE")),
            countries = countries.all,
            selectedCode = "ES",
            onPick = {},
        )
    }
}
