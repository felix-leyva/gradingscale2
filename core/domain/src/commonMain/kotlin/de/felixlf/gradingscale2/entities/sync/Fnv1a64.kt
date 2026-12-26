package de.felixlf.gradingscale2.entities.sync

/** A small stable hash, the same on every platform. Not for security: it only tells whether a row changed. */
internal object Fnv1a64 {
    private const val OFFSET_BASIS = 0xcbf29ce484222325uL
    private const val PRIME = 0x100000001b3uL
    private const val HEX_DIGITS = 16

    fun hex(text: String): String = text.encodeToByteArray()
        .fold(OFFSET_BASIS) { hash, byte -> (hash xor byte.toUByte().toULong()) * PRIME }
        .toString(HEX_DIGITS)
        .padStart(HEX_DIGITS, '0')
}
