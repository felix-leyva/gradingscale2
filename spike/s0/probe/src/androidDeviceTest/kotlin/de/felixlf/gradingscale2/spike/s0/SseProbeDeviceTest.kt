package de.felixlf.gradingscale2.spike.s0

import android.util.Log
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** 10.0.2.2 is the host: database emulator on 9000, `fake-sse.mjs` on 8765. */
class SseProbeDeviceTest {
    @Test
    fun serverSentEvents() = runBlocking {
        val rows = runSseSuite(ProbeServers.at("10.0.2.2", "android-api${android.os.Build.VERSION.SDK_INT}"))
        rows.forEach { Log.i("S0", it.toString()) }
        assertEquals(emptyList<String>(), failedScenarios(rows))
    }
}
