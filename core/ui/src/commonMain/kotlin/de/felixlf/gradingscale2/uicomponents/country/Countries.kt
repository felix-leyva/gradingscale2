package de.felixlf.gradingscale2.uicomponents.country

import de.felixlf.gradingscale2.entities.sharing.SearchKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

object Countries {
    /** By name, with accented letters where their base letter is. */
    val all: ImmutableList<CountryOption> = countryTable.sortedBy { SearchKey.of(it.name) }.toImmutableList()

    private val byCode: Map<String, CountryOption> = countryTable.associateBy { it.code }

    private val nameKeys: Map<String, String> = countryTable.associate { it.code to countrySearchKey(it.name) }

    private val aliasKeys: Map<String, List<String>> = countryAliases.mapValues { (_, aliases) -> aliases.map(::countrySearchKey) }

    fun byCode(code: String): CountryOption? = byCode[code]

    /** The country which [name] is the whole name of, or another name of; null for anything else. */
    fun named(name: String): CountryOption? {
        val key = countrySearchKey(name)
        return all.find { nameKeys.getValue(it.code) == key || key in aliasKeys[it.code].orEmpty() }
    }

    /**
     * The countries for what was typed, whatever its case and accents: first one which is also known by exactly that
     * ("UK"), then names which start with it, then names which contain it.
     */
    fun matching(query: String): ImmutableList<CountryOption> {
        val key = countrySearchKey(query)
        if (key.isEmpty()) return all
        val known = all.filter { key in aliasKeys[it.code].orEmpty() }
        val starting = all.filter { country -> keysOf(country).any { it.startsWith(key) } }
        val containing = all.filter { key in nameKeys.getValue(it.code) }
        return (known + starting + containing).distinct().toImmutableList()
    }

    private fun keysOf(country: CountryOption): List<String> = listOf(nameKeys.getValue(country.code)) + aliasKeys[country.code].orEmpty()
}
