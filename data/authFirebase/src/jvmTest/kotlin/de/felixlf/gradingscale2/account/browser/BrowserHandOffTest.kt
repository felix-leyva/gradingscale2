package de.felixlf.gradingscale2.account.browser

import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.AccountError
import de.felixlf.gradingscale2.entities.models.account.BrowserSignIn
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.net.ConnectException
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

@Suppress("ktlint:standard:function-naming")
class BrowserHandOffTest {
    private val page = FakeSignInPage()

    private fun createSUT(timeout: Duration = 5.minutes, opener: BrowserOpener = page) =
        BrowserHandOff(URI("https://school.test/desktop-signin"), opener, Dispatchers.IO, timeout)

    private fun test(block: suspend CoroutineScope.() -> Unit) = runBlocking { withTimeout(60_000) { block() } }

    private suspend fun BrowserHandOff.shownCode(): BrowserSignIn = waiting.first { it != null }!!

    private fun assertClosed(address: URI) {
        assertFailsWith<ConnectException> { rawHttp(address.port(), "GET", "/callback") }
    }

    @Test
    fun the_page_gets_the_port_state_and_key_in_the_fragment_and_hands_back_a_token() = test {
        val sut = createSUT()
        val result = async { sut.refreshToken() }
        val address = page.awaitOpened()
        val shown = sut.shownCode()

        assertEquals("https://school.test/desktop-signin", address.toString().substringBefore('#'))
        assertNull(address.rawQuery)
        assertEquals(handOffCode(address.parameter("key"), address.parameter("state")), shown.code)
        assertEquals(200, page.answer(address, "the-token").status)
        assertEquals("the-token".right(), result.await())
        assertNull(sut.waiting.value)
        assertClosed(address)
    }

    @Test
    fun cancel_ends_the_wait_and_closes_the_listener() = test {
        val sut = createSUT()
        val result = async { sut.refreshToken() }
        val address = page.awaitOpened()
        sut.shownCode()

        sut.cancel()

        assertEquals(ProviderSignInError.Cancelled.left(), result.await())
        assertNull(sut.waiting.value)
        assertClosed(address)
    }

    @Test
    fun a_cancel_after_the_accepted_answer_changes_nothing() = test {
        val sut = createSUT()
        val result = async { sut.refreshToken() }
        val address = page.awaitOpened()

        page.answer(address, "the-token")
        sut.cancel()

        assertEquals("the-token".right(), result.await())
    }

    @Test
    fun without_an_answer_the_wait_times_out() = test {
        val sut = createSUT(timeout = 200.milliseconds)

        assertEquals(ProviderSignInError.BrowserTimedOut.left(), sut.refreshToken())
        assertNull(sut.waiting.value)
        assertClosed(page.awaitOpened())
    }

    @Test
    fun without_a_browser_it_says_so() = test {
        val closed = FakeSignInPage(canOpen = false)
        val sut = createSUT(opener = closed)

        assertEquals(ProviderSignInError.BrowserNotOpened.left(), sut.refreshToken())
        assertNull(sut.waiting.value)
        assertClosed(closed.awaitOpened())
    }

    @Test
    fun a_cancelled_caller_leaves_nothing_behind() = test {
        val sut = createSUT()
        val result = async(Dispatchers.Default) { sut.refreshToken() }
        val address = page.awaitOpened()

        result.cancelAndJoin()
        sut.openAgain()

        assertNull(sut.waiting.value)
        assertClosed(address)
        assertNull(withTimeoutOrNull(300) { page.awaitOpened() })
    }

    @Test
    fun a_listener_which_cannot_start_is_an_error_and_the_next_try_works() = test {
        var canListen = false
        val sut = BrowserHandOff(URI("https://school.test/desktop-signin"), page, Dispatchers.IO) { key, pending ->
            if (!canListen) throw IOException("loopback forbidden")
            LoopbackListener(key, pending)
        }

        assertEquals(ProviderSignInError.Failed(AccountError.Unexpected("loopback")).left(), sut.refreshToken())
        assertNull(sut.waiting.value)
        assertTrue(page.addresses.isEmpty())

        canListen = true
        val result = async { sut.refreshToken() }
        page.answer(page.awaitOpened(), "the-token")
        assertEquals("the-token".right(), result.await())
    }

    @Test
    fun the_page_can_be_opened_again_at_the_same_address() = test {
        val sut = createSUT()
        val result = async { sut.refreshToken() }
        val address = page.awaitOpened()
        sut.shownCode()

        sut.openAgain()

        assertEquals(address, page.awaitOpened())
        sut.cancel()
        result.await()
        sut.openAgain()
        assertEquals(2, page.addresses.size)
    }

    @Test
    fun a_new_wait_cancels_the_older_one_and_keeps_its_own_code() = test {
        val sut = createSUT()
        val older = async { sut.refreshToken() }
        val olderAddress = page.awaitOpened()
        val newer = async { sut.refreshToken() }
        val newerAddress = page.awaitOpened()

        assertEquals(ProviderSignInError.Cancelled.left(), older.await())
        assertEquals(handOffCode(newerAddress.parameter("key"), newerAddress.parameter("state")), sut.shownCode().code)
        assertClosed(olderAddress)
        page.answer(newerAddress, "newer-token")
        assertEquals("newer-token".right(), newer.await())
        assertTrue(olderAddress.parameter("state") != newerAddress.parameter("state"))
    }
}
