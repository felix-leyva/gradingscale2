package de.felixlf.gradingscale2.spike.s0

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

/** The simulator reaches the host directly: database emulator on 9000, `fake-sse.mjs` on 8765. */
class SseProbeIosTest {
    @Test
    fun serverSentEvents() = runBlocking {
        val rows = runSseSuite(ProbeServers.at("127.0.0.1", "ios"))
        rows.forEach(::println)
        assertEquals(emptyList(), failedScenarios(rows))
    }
}
