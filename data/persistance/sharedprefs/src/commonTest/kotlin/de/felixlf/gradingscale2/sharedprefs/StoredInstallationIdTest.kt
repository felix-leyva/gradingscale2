package de.felixlf.gradingscale2.sharedprefs

import arrow.core.None
import arrow.core.Some
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals

class StoredInstallationIdTest {
    private class FakePlace(var text: String? = null) : InstallationIdPlace {
        var isLocked = false
        var refusesWrites = false
        var losesWrites = false
        var writes = 0

        override suspend fun read(): String? {
            yield()
            check(!isLocked) { "locked" }
            return text
        }

        override suspend fun create(id: String) = write { text ?: id }

        override suspend fun replace(id: String) = write { id }

        private suspend fun write(newText: () -> String) {
            yield()
            writes++
            check(!refusesWrites) { "disk full" }
            if (!losesWrites) text = newText()
        }
    }

    private val ids = List(3) { "00000000-0000-4000-8000-00000000000$it" }

    private fun sut(place: FakePlace): StoredInstallationId {
        val next = ids.iterator()
        return StoredInstallationId(place) { next.next() }
    }

    @Test
    fun the_id_is_made_once_and_survives_a_restart() = runTest {
        val place = FakePlace()
        val sut = sut(place)
        assertEquals(0, place.writes, "nothing before somebody asks")
        repeat(2) { assertEquals(Some(ids[0]), sut.read()) }
        assertEquals(Some(ids[0]), StoredInstallationId(place) { ids[1] }.read())
        assertEquals(1, place.writes)
    }

    @Test
    fun two_first_reads_at_once_make_one_id() = runTest {
        val place = FakePlace()
        val sut = sut(place)
        assertEquals(List(2) { Some(ids[0]) }, List(2) { async { sut.read() } }.awaitAll())
        assertEquals(1, place.writes)
    }

    /** Two windows of the desktop app that start together: each has its own instance, and only the place is shared. */
    @Test
    fun two_processes_that_find_nothing_at_once_end_with_one_id() = runTest {
        val place = FakePlace()
        val processes = ids.take(2).map { id -> StoredInstallationId(place) { id } }
        val answers = processes.map { async { it.read() } }.awaitAll()
        assertEquals(2, place.writes, "both have found nothing")
        assertEquals(List(2) { Some(ids[0]) }, answers)
    }

    @Test
    fun what_is_no_id_is_replaced() = listOf("", " \n", "half-an-i").forEach { text ->
        runTest {
            val place = FakePlace(text)
            assertEquals(Some(ids[0]), sut(place).read(), text)
            assertEquals(ids[0], place.text)
        }
    }

    @Test
    fun a_line_break_that_somebody_added_changes_nothing() = runTest {
        assertEquals(Some(ids[2]), sut(FakePlace("${ids[2]}\n")).read())
    }

    /** Else a locked device would replace its id, and its own data would look like a copy. */
    @Test
    fun a_place_that_cannot_be_read_is_none_and_is_not_written() = runTest {
        val place = FakePlace(ids[2]).apply { isLocked = true }
        val sut = sut(place)
        assertEquals(None, sut.read())
        assertEquals(0, place.writes)
        place.isLocked = false
        assertEquals(Some(ids[2]), sut.read())
    }

    @Test
    fun an_id_that_was_not_stored_is_none() = runTest {
        assertEquals(None, sut(FakePlace().apply { refusesWrites = true }).read())
        assertEquals(None, sut(FakePlace().apply { losesWrites = true }).read())
    }
}
