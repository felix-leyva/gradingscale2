package de.felixlf.gradingscale2.sync

import de.felixlf.gradingscale2.entities.sync.transport.DoorbellSignal
import kotlin.test.Test
import kotlin.test.assertEquals

class StreamWatchTest {
    private val sut = StreamWatch()

    private fun assertState(health: StreamHealth, hasRung: Boolean, hasNews: Boolean) =
        assertEquals(listOf(health, hasRung, hasNews), listOf<Any>(sut.health, sut.hasRung, sut.hasNews))

    @Test
    fun it_begins_without_a_stream() {
        assertState(StreamHealth.Down, hasRung = false, hasNews = false)
        sut.onRoundBegins()
        assertState(StreamHealth.Down, hasRung = false, hasNews = false)
    }

    @Test
    fun the_first_ring_only_connects_and_a_round_after_it_proves_the_stream() {
        sut.onSignal(DoorbellSignal.Rang)
        assertState(StreamHealth.JustConnected, hasRung = true, hasNews = false)
        sut.onRoundBegins()
        assertState(StreamHealth.Up, hasRung = false, hasNews = false)
    }

    @Test
    fun a_later_ring_is_news_and_only_a_round_takes_it_away() {
        sut.onSignal(DoorbellSignal.Rang)
        sut.onSignal(DoorbellSignal.Rang)
        assertState(StreamHealth.JustConnected, hasRung = true, hasNews = true)
        sut.onSignal(DoorbellSignal.Lost)
        assertState(StreamHealth.Down, hasRung = true, hasNews = true)
        sut.onRoundBegins()
        assertState(StreamHealth.Down, hasRung = false, hasNews = false)
    }

    @Test
    fun a_ring_on_a_proven_stream_keeps_it_proven() {
        sut.onSignal(DoorbellSignal.Rang)
        sut.onRoundBegins()
        sut.onSignal(DoorbellSignal.Rang)
        assertState(StreamHealth.Up, hasRung = true, hasNews = true)
    }
}
