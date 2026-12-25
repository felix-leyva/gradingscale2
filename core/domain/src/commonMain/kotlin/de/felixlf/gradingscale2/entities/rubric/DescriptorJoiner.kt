package de.felixlf.gradingscale2.entities.rubric

/**
 * Writes several old texts into one cell. Works on paragraphs, so a text that is already part of a joined one is not
 * repeated when the scale is changed more than once.
 */
internal object DescriptorJoiner {
    private const val PARAGRAPH_BREAK = "\n\n"

    /** [texts] come from the better to the weaker level. One single text stays exactly as it was typed. */
    fun join(texts: List<String>): JoinedDescriptor {
        require(texts.isNotEmpty()) { "A cell is only written when a text belongs to it" }
        val paragraphsOfTexts = texts.map(::paragraphsOf)
        val newParagraphs = paragraphsOfTexts.mapIndexed { index, paragraphs ->
            paragraphs - paragraphsOfTexts.take(index).flatten().toSet()
        }
        val joinedCount = newParagraphs.drop(1).count { it.isNotEmpty() }
        return JoinedDescriptor(
            text = if (joinedCount == 0) texts.first() else newParagraphs.flatten().joinToString(PARAGRAPH_BREAK),
            joinedCount = joinedCount,
        )
    }

    private fun paragraphsOf(text: String): List<String> = text.trim().split(PARAGRAPH_BREAK).filter { it.isNotBlank() }
}
