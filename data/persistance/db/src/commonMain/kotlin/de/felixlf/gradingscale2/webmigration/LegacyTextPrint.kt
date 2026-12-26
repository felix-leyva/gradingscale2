package de.felixlf.gradingscale2.webmigration

/**
 * Length and 64-bit FNV-1a hash of a stored document: enough to see whether it changed after the copy (a tab with the old
 * app can still save), without keeping a second copy of the data.
 */
internal object LegacyTextPrint {
    fun of(text: String): String {
        val hash = text.fold(OFFSET_BASIS) { hash, character -> (hash xor character.code.toULong()) * PRIME }
        return "${text.length}:${hash.toString(HEX)}"
    }

    private const val OFFSET_BASIS: ULong = 0xcbf29ce484222325uL
    private const val PRIME: ULong = 0x100000001b3uL
    private const val HEX = 16
}
