package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.models.remote.CountryGradingScales
import de.felixlf.gradingscale2.entities.sharing.SearchKey
import de.felixlf.gradingscale2.uicomponents.country.Countries
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private val spaces = Regex("\\s+")

/**
 * The public grade scales for a country and a query. The catalogue files them under free names: one which is no country
 * ("International") is offered under every country, so that no scale can disappear.
 */
internal fun officialScales(
    catalogue: List<CountryGradingScales>,
    countryCode: String?,
    query: String,
): ImmutableList<OfficialScale> {
    val words = SearchKey.of(query).split(spaces).filter(String::isNotEmpty)
    return catalogue
        .filter { countryCode == null || Countries.named(it.country)?.code.let { code -> code == null || code == countryCode } }
        .flatMap { country -> country.gradesScalesNames.map { OfficialScale(country.country, it) } }
        .filter { scale -> words.all { it in SearchKey.of(scale.name) || it in SearchKey.of(scale.country) } }
        // The catalogue can name a scale twice; both would open the same one.
        .distinct()
        .toImmutableList()
}
