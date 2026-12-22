package de.felixlf.gradingscale2.utils

import de.felixlf.gradingscale2.di.getApplicationModule
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.koin.core.Koin
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopDispatcherProviderTest {

    /** Taken from the desktop Koin module, so the test also fails when another provider is bound there. */
    private val provider = Koin().apply { loadModules(listOf(getApplicationModule())) }.get<DispatcherProvider>()

    @Test
    fun io_runsOneTaskAtATime() = runBlocking {
        val active = AtomicInteger(0)
        val mostActive = AtomicInteger(0)

        List(4) {
            launch(provider.io) {
                mostActive.accumulateAndGet(active.incrementAndGet(), ::maxOf)
                Thread.sleep(50)
                active.decrementAndGet()
            }
        }.joinAll()

        assertEquals(1, mostActive.get())
    }
}
