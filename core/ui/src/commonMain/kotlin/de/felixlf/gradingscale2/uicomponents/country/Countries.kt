package de.felixlf.gradingscale2.uicomponents.country

import de.felixlf.gradingscale2.entities.sharing.SearchKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

object Countries {
    /** By name, with accented letters where their base letter is. */
    val all: ImmutableList<CountryOption> = countryTable.sortedBy { SearchKey.of(it.name) }.toImmutableList()

    private val byCode: Map<String, CountryOption> = countryTable.associateBy { it.code }

    fun byCode(code: String): CountryOption? = byCode[code]

    /** The countries whose name contains [query], whatever its case and accents; those which start with it first. */
    fun matching(query: String): ImmutableList<CountryOption> {
        val key = SearchKey.of(query)
        val (starting, rest) = all.partition { SearchKey.of(it.name).startsWith(key) }
        return (starting + rest.filter { key in SearchKey.of(it.name) }).toImmutableList()
    }
}
