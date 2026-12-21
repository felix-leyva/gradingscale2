package de.felixlf.gradingscale2.entities.features.classes.common

/** The avatar letters: first and last word, so "Anna-Lena Maria Becker" reads "AB" like the boards' "Anna Becker". */
internal object StudentInitials {
    private const val MISSING = "?"
    private val WHITESPACE = Regex("\\s+")

    fun of(name: String): String {
        val words = name.trim().split(WHITESPACE).filter { it.isNotEmpty() }
        if (words.isEmpty()) return MISSING
        val last = words.drop(1).lastOrNull()?.let(::firstLetter).orEmpty()
        return (firstLetter(words.first()) + last).uppercase()
    }

    /** A surrogate pair (emoji, rare scripts) stays whole: half a pair would render as a broken glyph. */
    private fun firstLetter(word: String): String =
        if (word.length > 1 && word[0].isHighSurrogate()) word.take(2) else word.take(1)
}
