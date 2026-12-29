package de.felixlf.gradingscale2.sync.setup

import de.felixlf.gradingscale2.sync.FakeDeletionRecord
import de.felixlf.gradingscale2.sync.FakeRemovalMark
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class DeletionWatchTest {
    private val record = FakeDeletionRecord()
    private val sut = DeletionWatch(record, FakeRemovalMark())

    private fun TestScope.watch() {
        backgroundScope.launch { sut.keepWatching() }
        runCurrent()
    }

    @Test
    fun the_record_is_pending_until_it_was_read_and_while_it_is_there() = runTest {
        assertTrue(sut.isPending.value)
        watch()
        assertFalse(sut.isPending.value)

        record.begin("uid-1")
        runCurrent()
        assertTrue(sut.isPending.value)

        record.store(null)
        runCurrent()
        assertFalse(sut.isPending.value)
    }

    @Test
    fun a_record_that_cannot_be_read_is_pending_and_read_again() = runTest {
        watch()
        record.failsOnNextRecord = true
        record.store(null)
        runCurrent()
        assertTrue(sut.isPending.value)

        advanceTimeBy(5.minutes)
        assertTrue(sut.isPending.value, "still unreadable")

        record.failsOnNextRecord = false
        advanceTimeBy(30.seconds)
        runCurrent()
        assertFalse(sut.isPending.value)

        record.begin("uid-1")
        runCurrent()
        assertTrue(sut.isPending.value, "the next record is heard")
    }
}
