package de.felixlf.gradingscale2.sharedprefs

import io.github.xxfast.kstore.Codec
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class AfterWriteCodecTest {

    private class FakeCodec(
        var stored: String? = null,
        private val failOnEncode: Boolean = false,
    ) : Codec<String> {
        override suspend fun encode(value: String?) {
            check(!failOnEncode) { "Disk full" }
            stored = value
        }

        override suspend fun decode(): String? = stored
    }

    @Test
    fun encode_runs_the_hook_after_each_write_and_sees_the_written_value() = runTest {
        val delegate = FakeCodec(stored = "old")
        val seenByHook = mutableListOf<String?>()
        val sut = AfterWriteCodec(delegate) { seenByHook += delegate.stored }

        sut.encode("first")
        sut.encode("second")
        sut.encode(null)

        assertEquals(listOf("first", "second", null), seenByHook)
    }

    @Test
    fun encode_skips_the_hook_and_rethrows_when_the_write_fails() = runTest {
        var hookRuns = 0
        val sut = AfterWriteCodec(FakeCodec(failOnEncode = true)) { hookRuns++ }

        assertFailsWith<IllegalStateException> { sut.encode("value") }
        assertEquals(0, hookRuns)
    }

    @Test
    fun decode_passes_through_without_running_the_hook() = runTest {
        val delegate = FakeCodec(stored = "value")
        var hookRuns = 0
        val sut = AfterWriteCodec(delegate) { hookRuns++ }

        assertEquals("value", sut.decode())
        delegate.stored = null
        assertNull(sut.decode())
        assertEquals(0, hookRuns)
    }
}
