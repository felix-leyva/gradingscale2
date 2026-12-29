package de.felixlf.gradingscale2.entities.features.export.xlsx

import kotlin.test.Test
import kotlin.test.assertEquals

class Crc32Test {
    @Test
    fun the_check_value_of_the_standard() {
        assertEquals(0xCBF43926.toInt(), Crc32.of("123456789".encodeToByteArray()))
    }

    @Test
    fun nothing_has_zero() {
        assertEquals(0, Crc32.of(ByteArray(0)))
    }

    @Test
    fun bytes_above_127_count_without_their_sign() {
        assertEquals(0xD202EF8D.toInt(), Crc32.of(byteArrayOf(0)))
        assertEquals(0xFF000000.toInt(), Crc32.of(byteArrayOf(-1)))
    }
}
