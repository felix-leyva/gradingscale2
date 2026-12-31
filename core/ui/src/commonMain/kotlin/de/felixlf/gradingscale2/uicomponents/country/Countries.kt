package de.felixlf.gradingscale2.uicomponents.country

/** ISO 3166-1. A share stores the code; the name is the one in the language of the app's texts. */
object Countries {
    private val english by lazy { CountryCatalog(countryTable) }
    private val german by lazy { CountryCatalog(namedBy(germanCountryNames)) }
    private val spanish by lazy { CountryCatalog(namedBy(spanishCountryNames)) }

    private val codes: Set<String> = countryTable.map { it.code }.toSet()

    /** [language] is the `content_language` of the texts, never the device's by itself; English for any other. */
    fun inLanguage(language: String): CountryCatalog = when (language) {
        "de" -> german
        "es" -> spanish
        else -> english
    }

    fun isCountry(code: String): Boolean = code in codes

    /**
     * The country which [name] is the whole English name of, or another name of ([countryAliases]); null for anything
     * else. Not by the app's language: the older public grade scales are filed under English names.
     */
    fun named(name: String): CountryOption? = english.named(name)

    private fun namedBy(names: Map<String, String>): List<CountryOption> =
        countryTable.map { CountryOption(it.code, names.getValue(it.code)) }
}
