package de.felixlf.gradingscale2.spike.s0

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

/** Needs the database emulator on 9000 and `fake-sse.mjs` on 8765. */
class SseProbeJvmTest {
    @Test
    fun serverSentEvents() = runBlocking {
        val rows = runSseSuite(ProbeServers.at("127.0.0.1", "jvm"))
        rows.forEach(::println)
        assertEquals(emptyList(), failedScenarios(rows))
    }
}
