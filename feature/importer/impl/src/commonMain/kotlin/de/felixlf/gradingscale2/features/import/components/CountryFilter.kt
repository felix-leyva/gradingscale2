package de.felixlf.gradingscale2.features.import.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.import_all_countries
import de.felixlf.gradingscale2.core.ui.resources.import_filter_by_country
import de.felixlf.gradingscale2.entities.models.remote.Country
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.DropboxSelector
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/** Always passes a non-null selection, so the selector's saved text is overwritten by the UIModel's truth. */
@Composable
internal fun CountryFilter(
    countries: ImmutableList<Country>,
    selectedCountry: Country?,
    onSelectCountry: (Country?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allCountries = stringResource(Res.string.import_all_countries)
    DropboxSelector(
        elements = (listOf(allCountries) + countries).toImmutableList(),
        selectedElement = selectedCountry ?: allCountries,
        onSelectElement = { picked -> onSelectCountry(picked.takeIf { it in countries }) },
        label = stringResource(Res.string.import_filter_by_country),
        modifier = modifier,
    )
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
