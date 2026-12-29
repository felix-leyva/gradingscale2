package de.felixlf.gradingscale2.synchost

import de.felixlf.gradingscale2.di.koinSetup
import de.felixlf.gradingscale2.entities.sync.RubricArrival
import de.felixlf.gradingscale2.entities.sync.RubricArrivalReport
import de.felixlf.gradingscale2.entities.sync.RubricArrivals
import io.github.aakira.napier.Napier
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.koin.core.context.stopKoin
import org.koin.mp.KoinPlatform
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

@OptIn(ExperimentalCoroutinesApi::class)
class RubricArrivalBusTest {
    private val bus = RubricArrivalBus()

    @AfterTest
    fun tearDown() {
        stopKoin()
        Napier.takeLogarithm()
    }

    /** With two of them the engine would report to one while the screens listen to the other. */
    @Test
    fun theAppHasOneBus_forTheEngineAndTheScreens() {
        koinSetup()
        val koin = KoinPlatform.getKoin()

        assertSame<Any>(koin.get<RubricArrivals>(), koin.get<RubricArrivalReport>())
    }

    @Test
    fun aListenerHearsWhatArrivesWhileItListens_andNothingFromBefore() = runTest {
        val heard = mutableListOf<RubricArrival>()
        bus.arrived(arrival(1))

        val listener = launch(UnconfinedTestDispatcher(testScheduler)) { bus.observe().toList(heard) }
        bus.arrived(arrival(2))
        runCurrent()
        listener.cancel()

        assertEquals(listOf(arrival(2)), heard)
    }

    /** The engine reports in the middle of a pull, so a listener that does not keep up must not hold it. */
    @Test
    fun aSlowListenerHoldsNobodyUp_andMissesTheOldest() = runTest {
        val heard = mutableListOf<RubricArrival>()
        val listener = launch { bus.observe().toList(heard) }
        runCurrent()

        repeat(100) { bus.arrived(arrival(it)) }
        runCurrent()
        listener.cancel()

        assertEquals((36 until 100).map(::arrival), heard)
    }

    private fun arrival(number: Int) = RubricArrival(rubricId = "r$number", deviceId = "laptop")
}
