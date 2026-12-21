package de.felixlf.gradingscale2.entities.features.classes.common

/**
 * Splits names for "9a, 9b and Spanish club": the UI joins [Parts.head] and [Parts.last] with its localised "and"
 * template. A pure splitter instead of a template lambda, because stringResource cannot be called inside one.
 */
internal object JoinWithAnd {
    private const val SEPARATOR = ", "

    data class Parts(val head: String, val last: String)

    /** null for zero or one name (shown as is); the order is kept, never sorted. */
    fun parts(names: List<String>): Parts? =
        if (names.size < 2) null else Parts(head = names.dropLast(1).joinToString(SEPARATOR), last = names.last())
}
