package de.felixlf.gradingscale2.entities.rubric

/**
 * A–Z for student and class names on every target: common Kotlin has no collator, and spec §5.1 asks for German order
 * with numbers compared as numbers ("Max 2" before "Max 10"). Keys, in order: (1) trimmed, lower-cased and folded
 * (ä→a, ö→o, ü→u, ß→ss and common Latin/Turkish diacritics) with digit runs compared by value; (2) the lower-cased
 * trimmed name, so "Arger" < "Ärger"; (3) the raw name, so "Tim Krüger" < "tim krüger". Fully equal names keep their
 * input order in a stable sort, which keeps the oldest of two "Anna"s first. Deviation from ICU: (3) puts upper case
 * first.
 */
object NameOrder : Comparator<String> {
    private val TOKEN = Regex("[0-9]+|[^0-9]")

    internal val FOLDS: Map<Char, String> = buildMap {
        "àáâãäå".forEach { put(it, "a") }
        put('ç', "c")
        "èéêë".forEach { put(it, "e") }
        "ìíîïı".forEach { put(it, "i") }
        put('ñ', "n")
        "òóôõöø".forEach { put(it, "o") }
        "ùúûü".forEach { put(it, "u") }
        "ýÿ".forEach { put(it, "y") }
        put('ß', "ss")
        put('ğ', "g")
        put('ş', "s")
        put('ł', "l")
    }

    override fun compare(first: String, second: String): Int {
        val byFoldedTokens = compareTokens(tokens(first), tokens(second))
        if (byFoldedTokens != 0) return byFoldedTokens
        val byLowerCase = lowerKey(first).compareTo(lowerKey(second))
        return if (byLowerCase != 0) byLowerCase else first.compareTo(second)
    }

    private fun lowerKey(name: String): String = name.trim().lowercase()

    private fun tokens(name: String): List<String> {
        val folded = lowerKey(name).asIterable().joinToString("") { char -> FOLDS[char] ?: char.toString() }
        return TOKEN.findAll(folded).map { it.value }.toList()
    }

    private fun compareTokens(first: List<String>, second: List<String>): Int =
        first.asSequence()
            .zip(second.asSequence(), ::compareToken)
            .firstOrNull { it != 0 }
            ?: first.size.compareTo(second.size)

    private fun compareToken(first: String, second: String): Int =
        if (first.isNumber() && second.isNumber()) compareNumbers(first, second) else first.compareTo(second)

    /** By value without parsing, so digit runs longer than Long never overflow. */
    private fun compareNumbers(first: String, second: String): Int {
        val firstDigits = first.trimStart('0')
        val secondDigits = second.trimStart('0')
        val byLength = firstDigits.length.compareTo(secondDigits.length)
        return if (byLength != 0) byLength else firstDigits.compareTo(secondDigits)
    }

    private fun String.isNumber(): Boolean = first() in '0'..'9'
}
