package de.felixlf.gradingscale2.account.browser

import arrow.core.right
import de.felixlf.gradingscale2.entities.models.account.ProviderSignInError
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.ConnectException
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.URI
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("ktlint:standard:function-naming")
class LoopbackListenerTest {
    private val key = HandOffKey.create(SecureRandom())
    private val pending = PendingHandOff()
    private val sut = LoopbackListener(key, pending)
    private val page = FakeSignInPage()
    private val address = URI("https://school.test/desktop-signin#port=${sut.port}&state=${key.state}&key=${key.publicKey}")

    @AfterTest
    fun tearDown() = sut.close()

    private fun answer() = runBlocking { withTimeout(5_000) { pending.await() } }

    @Test
    fun the_right_answer_ends_the_wait_with_its_token() {
        assertEquals(200, page.answer(address, "the-token").status)
        assertEquals("the-token".right(), answer())
    }

    /** Every wrong answer comes first: none of them may end the wait. */
    @Test
    fun wrong_answers_are_refused_and_the_wait_goes_on() {
        val right = page.form(address, "the-token")
        val host = mapOf("Host" to "127.0.0.1:${sut.port}", "Origin" to "http://127.0.0.1:${sut.port}")
        val refusals = listOf(
            "get" to rawHttp(sut.port, "GET", "/complete").status,
            "put" to rawHttp(sut.port, "PUT", "/complete", host, right).status,
            "other path" to rawHttp(sut.port, "POST", "/complete/more", host, right).status,
            "root" to rawHttp(sut.port, "GET", "/").status,
            "host name" to rawHttp(sut.port, "POST", "/complete", host + ("Host" to "localhost:${sut.port}"), right).status,
            "rebound name" to rawHttp(sut.port, "POST", "/complete", host + ("Host" to "school.test:${sut.port}"), right).status,
            "web origin" to page.post(address, right, origin = "https://school.test").status,
            "no origin" to rawHttp(sut.port, "POST", "/complete", mapOf("Host" to "127.0.0.1:${sut.port}"), right).status,
            "null origin" to page.post(address, right, origin = "null").status,
            "no state" to page.post(address, right.replace("state=${key.state}", "state=")).status,
            "other state" to page.answer(address, state = "another-state").status,
            "shorter state" to page.answer(address, state = key.state.dropLast(1)).status,
            "no data" to page.post(address, "state=${key.state}").status,
            "not ours" to page.post(address, "state=${key.state}&key=AAAA&iv=AAAA&data=AAAA").status,
            "not base64" to page.post(address, "state=${key.state}&key=%%%&iv=!&data=?").status,
            "empty token" to page.answer(address, token = "").status,
            "too large" to page.post(address, right + "&more=" + "x".repeat(20_000)).status,
        )

        refusals.forEach { (case, status) -> assertTrue(status in 400..499, "$case: $status") }
        assertFalse(pending.isClaimed)
        assertEquals(200, page.post(address, right).status)
        assertEquals("the-token".right(), answer())
    }

    @Test
    fun a_second_answer_is_refused() {
        page.answer(address, "first")

        assertEquals(410, page.answer(address, "second").status)
        assertEquals("first".right(), answer())
    }

    @Test
    fun of_two_answers_at_once_exactly_one_wins() {
        val forms = listOf("one", "two").associateWith { page.form(address, it) }
        val start = CountDownLatch(1)
        val statuses = ConcurrentHashMap<String, Int>()
        val senders = forms.map { (token, form) ->
            thread {
                start.await()
                statuses[token] = page.post(address, form).status
            }
        }
        start.countDown()
        senders.forEach { it.join() }

        assertEquals(listOf(200, 410), statuses.values.sorted())
        assertEquals(statuses.entries.single { it.value == 200 }.key.right(), answer())
    }

    @Test
    fun after_a_cancel_the_right_answer_is_refused() {
        pending.end(ProviderSignInError.Cancelled)

        assertEquals(410, page.answer(address).status)
        assertTrue(answer().isLeft())
    }

    @Test
    fun a_client_which_sends_nothing_does_not_hold_up_the_answer() {
        Socket(InetAddress.getByName("127.0.0.1"), sut.port).use {
            assertEquals(200, page.answer(address).status)
        }
    }

    @Test
    fun the_callback_page_runs_only_its_own_script_and_is_not_kept() {
        val response = rawHttp(sut.port, "GET", "/callback")
        val nonce = Regex("script-src 'nonce-([^']+)'").find(response.headers.getValue("content-security-policy"))!!.groupValues[1]

        assertEquals(200, response.status)
        assertEquals("no-store", response.headers["cache-control"])
        assertEquals("no-referrer", response.headers["referrer-policy"])
        assertTrue("""<script nonce="$nonce">""" in response.body)
        assertTrue("fetch('/complete'" in response.body)
        assertFalse("{{" in response.body)
        assertFalse(key.state in response.body)
    }

    @Test
    fun it_listens_on_this_computer_only() {
        val others = NetworkInterface.getNetworkInterfaces().asSequence()
            .flatMap { it.inetAddresses.asSequence() }
            .filterNot { it.isLoopbackAddress || it.isLinkLocalAddress }

        others.forEach { other -> assertFailsWith<ConnectException>(other.hostAddress) { Socket(other, sut.port).close() } }
    }

    @Test
    fun a_closed_listener_takes_nothing() {
        sut.close()

        assertFailsWith<ConnectException> { rawHttp(sut.port, "GET", "/callback") }
    }
}
