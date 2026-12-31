package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.SearchKey

private val spaces = Regex("\\s+")

/** The words of [query] in the form of [SearchKey]: every one of them has to be found. */
internal fun searchWords(query: String): List<String> = SearchKey.of(query).split(spaces).filter(String::isNotEmpty)
