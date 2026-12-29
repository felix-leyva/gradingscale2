package de.felixlf.gradingscale2.entities.features.export.xlsx

/** The reflected polynomial of ZIP (CRC-32/ISO-HDLC). */
private const val POLYNOMIAL = 0xEDB88320.toInt()

/** Common Kotlin has no CRC-32. */
internal object Crc32 {
    private val table = IntArray(256) { index ->
        (0 until Byte.SIZE_BITS).fold(index) { value, _ -> if (value and 1 != 0) (value ushr 1) xor POLYNOMIAL else value ushr 1 }
    }

    fun of(bytes: ByteArray): Int = bytes.fold(-1) { crc, byte -> table[(crc xor byte.toInt()) and 0xFF] xor (crc ushr 8) }.inv()
}
