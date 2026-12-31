package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import de.felixlf.gradingscale2.entities.sharing.SearchKey
import de.felixlf.gradingscale2.uicomponents.country.Countries
import de.felixlf.gradingscale2.uicomponents.country.CountryCatalog
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private val spaces = Regex("\\s+")

/**
 * The public grade scales for a country and a query. The catalogue files them under free names: one which is no country
 * ("International") is offered under every country, so that no scale can disappear. The query also finds the country by
 * the name the screen shows for it in [countries].
 */
internal fun officialScales(
    catalogue: List<CountryGradingScales>,
    countryCode: String?,
    query: String,
    countries: CountryCatalog,
): ImmutableList<OfficialScale> {
    val words = SearchKey.of(query).split(spaces).filter(String::isNotEmpty)
    return catalogue
        .filter { countryCode == null || Countries.named(it.country)?.code.let { code -> code == null || code == countryCode } }
        .flatMap { country ->
            val countryKeys = listOf(country.country, countries.shownName(country.country)).map(SearchKey::of)
            country.gradesScalesNames
                .filter { name -> words.all { word -> word in SearchKey.of(name) || countryKeys.any { word in it } } }
                .map { OfficialScale(country.country, it) }
        }
        // The catalogue can name a scale twice; both would open the same one.
        .distinct()
        .toImmutableList()
}
