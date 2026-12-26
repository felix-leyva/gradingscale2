package de.felixlf.gradingscale2.spike.s0

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test

/** The Android agent of the real-server check: `am instrument -e s0Control http://10.0.2.2:<port>`. */
class AgentDeviceTest {
    @Test
    fun agent() {
        val control = InstrumentationRegistry.getArguments().getString("s0Control")
        assumeTrue("no control server given", control != null)
        runBlocking { runAgent(control!!, "android") }
    }
}
