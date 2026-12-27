package de.felixlf.gradingscale2.entities.sharing

/**
 * Whole words only, because a part of a word matches harmless ones ("assessment", "Scunthorpe"). Accents are kept
 * ([SearchKey] drops them): "coño" without its tilde is "cono", a cone.
 */
internal object WordFilter {
    private val combiningMarks = '\u0300'..'\u036F'

    /** Some keyboards and platforms write an accent as a mark of its own; these are the ones the list needs. */
    private val composed: Map<String, String> = buildMap {
        "nñNÑ".chunked(2).forEach { put("${it[0]}\u0303", "${it[1]}") }
        "aáeéiíoóuúAÁEÉIÍOÓUÚ".chunked(2).forEach { put("${it[0]}\u0301", "${it[1]}") }
        "aäeëiïoöuüAÄEËIÏOÖUÜ".chunked(2).forEach { put("${it[0]}\u0308", "${it[1]}") }
    }

    /** The first blocked word of [text], as it was typed. */
    fun firstBlocked(text: String): String? = composed.entries
        .fold(text) { result, (separate, single) -> result.replace(separate, single) }
        .split { !it.isLetterOrDigit() && it !in combiningMarks }
        .firstOrNull { it.lowercase() in BlockedWords.all }

    private fun String.split(isSeparator: (Char) -> Boolean): List<String> =
        map { if (isSeparator(it)) ' ' else it }.joinToString("").split(' ')
}
