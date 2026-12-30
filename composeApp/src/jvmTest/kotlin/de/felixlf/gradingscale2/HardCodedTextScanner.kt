package de.felixlf.gradingscale2

/** Finds texts written into the UI as literals; see [HardCodedTextTest] for what it cannot see. */
internal object HardCodedTextScanner {
    /** Not to be translated. */
    private val ALLOWED = setOf(
        // The name of the product, as the title of the desktop window.
        "Grading Scale",
    )

    private val LITERAL_FOR_THE_USER = Regex(
        """(\bText\(|\b(?:text|contentDescription|title|label|placeholder|tooltipText)\s*=(?!=))\s*"((?:\\.|\$\{[^}]*\}|[^"\\\n])*)"""",
    )
    private val TEMPLATE = Regex("""\$\{[^}]*\}|\$\w+""")
    private val WORD = Regex("""\p{L}{2,}""")
    private val ANIMATION_LABEL = Regex("""[a-z0-9_]+""")
    private val PREVIEW_ANNOTATION = Regex("""(?m)^\s*@(?:\w*Previews?)\b""")
    private val PREVIEW_FUNCTION = Regex("""^(?:(?:private|internal|public)\s+)?fun\s+\w*Preview""")
    private val TOP_LEVEL_START = Regex("""^(?:@|/|(?:private|internal|public|fun|class|val|var|data|object|sealed|enum|const)\b)""")

    fun literals(source: String): List<String> = LITERAL_FOR_THE_USER
        .findAll(withoutPreviews(source))
        .filterNot { it.groupValues[1].startsWith("label") && ANIMATION_LABEL.matches(it.groupValues[2]) }
        .map { it.groupValues[2] }
        .filter { it !in ALLOWED && WORD.containsMatchIn(TEMPLATE.replace(it, "")) }
        .toList()

    private fun withoutPreviews(source: String): String {
        val shipped = PREVIEW_ANNOTATION.find(source)?.let { source.substring(0, it.range.first) } ?: source
        var isInPreview = false
        return shipped.lineSequence()
            .filter { line ->
                if (PREVIEW_FUNCTION.containsMatchIn(line)) {
                    isInPreview = true
                } else if (isInPreview && TOP_LEVEL_START.containsMatchIn(line)) {
                    isInPreview = false
                }
                !isInPreview && !line.trimStart().startsWith("//") && !line.trimStart().startsWith("*")
            }
            .joinToString("\n")
    }
}
