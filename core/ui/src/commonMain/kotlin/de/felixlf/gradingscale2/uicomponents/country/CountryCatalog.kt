package de.felixlf.gradingscale2.uicomponents.country

import de.felixlf.gradingscale2.entities.sharing.SearchKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The countries with their names in one language. A search also knows their English and other names. */
class CountryCatalog internal constructor(countries: List<CountryOption>) {
    /** By name, with accented letters where their base letter is. */
    val all: ImmutableList<CountryOption> = countries.sortedBy { SearchKey.of(it.name) }.toImmutableList()

    private val byCode: Map<String, CountryOption> = countries.associateBy { it.code }

    private val nameKeys: Map<String, String> = countries.associate { it.code to countrySearchKey(it.name) }

    private val englishKeys: Map<String, String> = countryTable.associate { it.code to countrySearchKey(it.name) }

    private val aliasKeys: Map<String, List<String>> = countryAliases.mapValues { (_, aliases) -> aliases.map(::countrySearchKey) }

    fun byCode(code: String): CountryOption? = byCode[code]

    /**
     * How a screen shows the free name a public grade scale is filed under: in this language if it is a country, else as
     * it is. For showing and searching only; the filed name stays the key.
     */
    fun shownName(filedName: String): String = Countries.named(filedName)?.let { byCode(it.code) }?.name ?: filedName

    /** The country which [name] is the whole name of, or another name of; null for anything else. */
    internal fun named(name: String): CountryOption? {
        val key = countrySearchKey(name)
        return all.find { nameKeys.getValue(it.code) == key || isAlias(it, key) }
    }

    /**
     * The countries for what was typed, whatever its case and accents: first one which is also known by exactly that
     * ("UK"), then names which start with it, then names which contain it. The names on the screen come before the
     * English ones, so that "Island" offers Iceland first in German.
     */
    fun matching(query: String): ImmutableList<CountryOption> {
        val key = countrySearchKey(query)
        if (key.isEmpty()) return all
        val known = all.filter { isAlias(it, key) }
        val starting = all.filter { country ->
            nameKeys.getValue(country.code).startsWith(key) || aliasKeys[country.code].orEmpty().any { it.startsWith(key) }
        }
        val startingInEnglish = all.filter { englishKeys.getValue(it.code).startsWith(key) }
        val containing = all.filter { key in nameKeys.getValue(it.code) }
        val containingInEnglish = all.filter { key in englishKeys.getValue(it.code) }
        return (known + starting + startingInEnglish + containing + containingInEnglish).distinct().toImmutableList()
    }

    private fun isAlias(country: CountryOption, key: String): Boolean = key in aliasKeys[country.code].orEmpty()
}
