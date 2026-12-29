package de.felixlf.gradingscale2.entities.features.export

/** With ".csv" at most 244 bytes of UTF-8: a file system allows 255. */
private const val MAX_NAME_LENGTH = 80

/** What at least one file system refuses in a name. */
private const val RESERVED_CHARACTERS = "<>:\"/\\|?*"

/**
 * A name every system accepts, made of texts a teacher typed, such as an evaluation and its class. Blank [parts] are left
 * out; [fallback] is the name when nothing is left.
 */
fun csvFileName(vararg parts: String, fallback: String): String {
    val name = parts.map(::withoutReservedCharacters)
        .filter { it.isNotEmpty() }
        .joinToString(" ")
        .take(MAX_NAME_LENGTH)
        .dropLastWhile { it.isHighSurrogate() }
        .trimEnds()
    return "${name.ifEmpty { fallback }}.csv"
}

private fun withoutReservedCharacters(text: String): String = text
    .map { character ->
        when {
            character.isWhitespace() -> ' '
            character.isISOControl() || character in RESERVED_CHARACTERS -> '-'
            else -> character
        }
    }
    .joinToString("")
    .trimEnds()

/** Windows drops dots and spaces at the end, and a dot in front hides a file elsewhere. */
private fun String.trimEnds(): String = trim { it == ' ' || it == '.' }
