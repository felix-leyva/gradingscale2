package de.felixlf.gradingscale2.entities.sharing

import de.felixlf.gradingscale2.entities.rubric.NameOrder

/** The form of a text in which shared items are searched: lower case and without accents. */
object SearchKey {
    /** The server's limit for a stored key. */
    const val MAX_LENGTH = 120

    private val combiningMarks = '\u0300'..'\u036F'

    private val folds: Map<Char, String> = NameOrder.FOLDS + buildMap {
        "ąăā".forEach { put(it, "a") }
        "ćč".forEach { put(it, "c") }
        "ďđ".forEach { put(it, "d") }
        "ęěēė".forEach { put(it, "e") }
        "īį".forEach { put(it, "i") }
        "ńň".forEach { put(it, "n") }
        "őō".forEach { put(it, "o") }
        put('ř', "r")
        "śš".forEach { put(it, "s") }
        "ťţț".forEach { put(it, "t") }
        put('ș', "s")
        "ůűū".forEach { put(it, "u") }
        "źżž".forEach { put(it, "z") }
        put('æ', "ae")
        put('œ', "oe")
    }

    /** Accents are dropped also where a keyboard or platform writes them as separate marks. */
    fun of(text: String): String = text.trim()
        .lowercase()
        .filterNot { it in combiningMarks }
        .asIterable()
        .joinToString("") { folds[it] ?: it.toString() }
        .take(MAX_LENGTH)
        .dropLastWhile { it.isHighSurrogate() }
}
