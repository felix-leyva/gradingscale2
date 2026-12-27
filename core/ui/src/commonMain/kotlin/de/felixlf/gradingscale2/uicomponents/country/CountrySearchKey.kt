package de.felixlf.gradingscale2.uicomponents.country

import de.felixlf.gradingscale2.entities.sharing.SearchKey

private val saint = Regex("\\bst\\b\\.? *")
private val spaces = Regex(" +")

/** [SearchKey] plus the ways a country name is spelled: "St." or "Saint", "&" or "and", either apostrophe, dots, hyphens. */
internal fun countrySearchKey(text: String): String = SearchKey.of(text)
    .replace('’', '\'')
    .replace('-', ' ')
    .replace("&", "and")
    .replace(saint, "saint ")
    .replace(".", "")
    .replace(spaces, " ")
