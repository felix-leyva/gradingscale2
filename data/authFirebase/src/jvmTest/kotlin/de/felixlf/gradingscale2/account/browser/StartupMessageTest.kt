package de.felixlf.gradingscale2.account.browser

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StartupMessageTest {
    private fun textOf(chunks: List<ByteArray>): String = chunks.fold(ByteArray(0), ByteArray::plus).decodeToString()

    @Test
    fun isCutIntoChunksOfTwentyBytesAndEndedByZeros() {
        val chunks = StartupMessage("gradingscale-1-7_TIME7", screen = 0).chunks

        val message = "new: ID=\"gradingscale-1-7_TIME7\" NAME=\"Sign in\" SCREEN=0"
        assertTrue(chunks.all { it.size == 20 })
        assertEquals(message, textOf(chunks).trimEnd('\u0000'))
        assertEquals(0, chunks.last().last())
    }

    @Test
    fun aTextWhichFillsTheLastChunkGetsItsEndInOneMore() {
        // With this id the text is 60 bytes long.
        val chunks = StartupMessage("x".repeat(26), screen = 0).chunks

        assertEquals(4, chunks.size)
        assertTrue(chunks.last().all { it == 0.toByte() })
    }
}
