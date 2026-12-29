package de.felixlf.gradingscale2.utils

import java.util.Locale

private val variablesByPrecedence = listOf("LC_ALL", "LC_NUMERIC", "LANG")
private val languageAndRegion = Regex("[a-z]{2,3}(_([A-Z]{2}|[0-9]{3}))?")

/** The first variable that is not empty decides, as in POSIX. Null when its value names no locale Java can read. */
internal fun posixNumericLocale(environment: (String) -> String?): Locale? {
    val value = variablesByPrecedence.firstNotNullOfOrNull { environment(it)?.takeIf(String::isNotEmpty) } ?: return null
    val name = value.substringBefore('.').substringBefore('@')
    return when {
        name == "C" || name == "POSIX" -> Locale.ROOT
        languageAndRegion.matches(name) -> Locale.forLanguageTag(name.replace('_', '-'))
        else -> null
    }
}
