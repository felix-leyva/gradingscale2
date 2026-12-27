package de.felixlf.gradingscale2.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

/** What [SyncWorkerTest] cannot reach, because there every signal arrives at a moment of its own. */
class RoundTimingTest {
    private val time = TestTimeSource()

    private fun timing(runsWhileHidden: Boolean, isVisible: Boolean) =
        RoundTiming(time, runsWhileHidden, isVisible, newestEntry = 0)

    private fun RoundTiming.round(result: RoundResult = RoundResult.Done) {
        onRoundBegins()
        onRoundEnds(result)
    }

    /** The loop hears the present state first, which can be after the first round began. */
    @Test
    fun hearing_that_the_app_is_still_visible_starts_nothing() {
        val sut = timing(runsWhileHidden = true, isVisible = true)
        sut.round()
        sut.onSignal(LoopSignal.Visibility(true))
        assertEquals(30.seconds, sut.remaining())
        sut.onSignal(LoopSignal.Visibility(false))
        assertEquals(10.minutes, sut.remaining())
        sut.onSignal(LoopSignal.Visibility(true))
        assertEquals(Duration.ZERO, sut.remaining())
    }

    @Test
    fun hearing_that_the_app_is_still_hidden_starts_nothing() {
        val sut = timing(runsWhileHidden = true, isVisible = false)
        sut.round()
        sut.onSignal(LoopSignal.Visibility(false))
        assertEquals(10.minutes, sut.remaining())
    }

    @Test
    fun a_hidden_phone_waits_for_ever_even_if_asked() {
        val sut = timing(runsWhileHidden = false, isVisible = false)
        assertEquals(Duration.INFINITE, sut.remaining())
        sut.onSignal(LoopSignal.Start)
        assertEquals(Duration.INFINITE, sut.remaining())
        sut.onSignal(LoopSignal.Visibility(true))
        assertEquals(Duration.ZERO, sut.remaining())
    }

    /** The loop may read it only after a long round. */
    @Test
    fun a_change_counts_from_the_moment_it_was_made() {
        val sut = timing(runsWhileHidden = true, isVisible = true)
        val madeAt = time.markNow()
        sut.onRoundBegins()
        time += 1.seconds
        sut.onRoundEnds(RoundResult.Done)
        sut.onSignal(LoopSignal.Entry(newestEntry = 1, at = madeAt))
        assertEquals(0.5.seconds, sut.remaining())
    }
}
