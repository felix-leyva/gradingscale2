package de.felixlf.gradingscale2.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class LocalChangeWatchTest {
    private val time = TestTimeSource()
    private val sut = LocalChangeWatch(newestEntry = 5)

    private fun entry(id: Long) = sut.onEntry(id, time.markNow())

    @Test
    fun an_entry_that_is_not_newer_is_the_engine_at_work() {
        entry(5)
        entry(3)
        assertEquals(Duration.INFINITE, sut.remaining())
    }

    /** `syncable` can be empty again, and then the highest id falls to 0. */
    @Test
    fun the_highest_id_ever_seen_counts() {
        entry(7)
        sut.onRoundBegins()
        entry(0)
        entry(7)
        assertEquals(Duration.INFINITE, sut.remaining())
        entry(8)
        assertEquals(1.5.seconds, sut.remaining())
    }

    @Test
    fun the_quiet_time_counts_from_the_last_change_and_the_limit_from_the_first() {
        entry(6)
        time += 1.seconds
        assertEquals(500.milliseconds, sut.remaining())
        entry(7)
        assertEquals(1.5.seconds, sut.remaining())
        time += 8.seconds
        entry(8)
        assertEquals(1.seconds, sut.remaining())
        time += 2.seconds
        assertEquals((-1).seconds, sut.remaining())
    }

    @Test
    fun a_round_takes_all_changes_along() {
        entry(6)
        time += 5.seconds
        sut.onRoundBegins()
        assertEquals(Duration.INFINITE, sut.remaining())
        entry(7)
        time += 1.seconds
        assertEquals(500.milliseconds, sut.remaining())
    }
}
