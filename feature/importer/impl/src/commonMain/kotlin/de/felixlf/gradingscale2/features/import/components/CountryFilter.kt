package de.felixlf.gradingscale2.features.import.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.import_all_countries
import de.felixlf.gradingscale2.core.ui.resources.import_filter_by_country
import de.felixlf.gradingscale2.entities.models.remote.Country
import de.felixlf.gradingscale2.entities.sharing.SearchKey
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.DropboxSelector
import de.felixlf.gradingscale2.uicomponents.country.CountryCatalog
import de.felixlf.gradingscale2.uicomponents.country.localizedCountries
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Offers the [countries] by the names shown for them, in that order, and hands back the filed name. Always passes a
 * non-null selection, so the selector's saved text is overwritten by the UIModel's truth.
 */
@Composable
internal fun CountryFilter(
    countries: ImmutableList<Country>,
    selectedCountry: Country?,
    onSelectCountry: (Country?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allCountries = stringResource(Res.string.import_all_countries)
    val labels = countryLabels(countries, localizedCountries())
    DropboxSelector(
        elements = (listOf(allCountries) + labels.keys).toImmutableList(),
        selectedElement = labels.entries.firstOrNull { it.value == selectedCountry }?.key ?: allCountries,
        onSelectElement = { picked -> onSelectCountry(labels[picked]) },
        label = stringResource(Res.string.import_filter_by_country),
        modifier = modifier,
    )
}

/** Filed name by label. Two filed names of one country ("USA", "United States") keep their own, so both can be picked. */
private fun countryLabels(filedNames: List<Country>, countries: CountryCatalog): Map<String, Country> {
    val shown = filedNames.associateWith(countries::shownName)
    val repeated = shown.values.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
    return filedNames
        .associateBy { if (shown.getValue(it) in repeated) it else shown.getValue(it) }
        .entries
        .sortedBy { SearchKey.of(it.key) }
        .associate { it.key to it.value }
}

@Preview(showBackground = true)
@Composable
private fun CountryFilterPreview() = AppTheme {
    CountryFilter(
        countries = persistentListOf("Germany", "Spain"),
        selectedCountry = null,
        onSelectCountry = {},
    )
}
