package de.felixlf.gradingscale2.account.browser

import arrow.core.Either
import arrow.core.right
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.Executors

/**
 * Takes the one answer of the sign-in page, on 127.0.0.1 only. The page navigates to `/callback#…`, and the page served
 * there posts that fragment to `/complete`: a fragment never reaches a server by itself. A wrong answer is refused and
 * the wait goes on, or any web page could end a sign-in by guessing the port. Logs nothing: all of it is secret.
 */
internal class LoopbackListener(
    private val key: HandOffKey,
    private val pending: PendingHandOff,
) : AutoCloseable {
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getByName(HOST), 0), 0)
    private val pool = Executors.newFixedThreadPool(THREADS) { Thread(it, "desktop-sign-in").apply { isDaemon = true } }
    private val random = SecureRandom()

    val port: Int = server.address.port

    init {
        // One context for everything: createContext matches prefixes, so the paths are compared here.
        server.createContext("/") { exchange ->
            try {
                handle(exchange)
            } finally {
                exchange.close()
            }
        }
        server.executor = pool
        server.start()
    }

    override fun close() {
        server.stop(0)
        pool.shutdown()
    }

    private fun handle(exchange: HttpExchange) {
        // Only the address which the app opened; a name which resolves to us does not count.
        if (exchange.requestHeaders.getFirst("Host") != "$HOST:$port") return exchange.answer(FORBIDDEN)
        when (exchange.requestMethod to exchange.requestURI.path) {
            "GET" to "/callback" -> exchange.servePage()
            "POST" to "/complete" -> exchange.complete()
            else -> exchange.answer(NOT_FOUND)
        }
    }

    private fun HttpExchange.complete() {
        if (requestHeaders.getFirst("Origin") != "http://$HOST:$port") return answer(FORBIDDEN)
        val body = requestBody.readNBytes(MAX_BODY_BYTES + 1)
        if (body.size > MAX_BODY_BYTES) return answer(TOO_LARGE)
        val token = tokenIn(body.decodeToString()) ?: return answer(FORBIDDEN)
        if (!pending.claim()) return answer(GONE)
        try {
            answer(OK)
            // The exchange: sent before the wait ends, which stops the server.
            this.close()
        } finally {
            pending.finish(token.right())
        }
    }

    /** Null unless the form names our state and its token opens with our key. */
    private fun tokenIn(form: String): String? {
        val fields = form.split('&').associateBy({ it.substringBefore('=') }, ::valueOf)
        if (!key.isState(fields["state"].orEmpty())) return null
        val opened = key.open(fields["key"].orEmpty(), fields["iv"].orEmpty(), fields["data"].orEmpty())
        return opened.getOrNull()?.takeIf(String::isNotEmpty)
    }

    /** Empty for a value which is not URL-encoded, which no check accepts. */
    private fun valueOf(field: String): String {
        val value = field.substringAfter('=', missingDelimiterValue = "")
        return Either.catch { URLDecoder.decode(value, Charsets.UTF_8) }.getOrNull().orEmpty()
    }

    private fun HttpExchange.servePage() {
        val nonce = Base64.getEncoder().encodeToString(ByteArray(NONCE_BYTES).also(random::nextBytes))
        responseHeaders.add(
            "Content-Security-Policy",
            "default-src 'none'; script-src 'nonce-$nonce'; style-src 'nonce-$nonce'; connect-src 'self'; " +
                "base-uri 'none'; form-action 'none'; frame-ancestors 'none'",
        )
        responseHeaders.add("Content-Type", "text/html; charset=utf-8")
        answer(OK, callbackPage.replace("{{nonce}}", nonce).encodeToByteArray())
    }

    private fun HttpExchange.answer(status: Int, body: ByteArray = ByteArray(0)) {
        responseHeaders.add("Cache-Control", "no-store")
        responseHeaders.add("Referrer-Policy", "no-referrer")
        // -1 means "no body"; 0 would mean a body of unknown length.
        sendResponseHeaders(status, if (body.isEmpty()) -1 else body.size.toLong())
        if (body.isNotEmpty()) responseBody.write(body)
    }

    private companion object {
        const val HOST = "127.0.0.1"
        const val THREADS = 4
        const val NONCE_BYTES = 16
        const val MAX_BODY_BYTES = 16 * 1024
        const val OK = 200
        const val FORBIDDEN = 403
        const val NOT_FOUND = 404
        const val GONE = 410
        const val TOO_LARGE = 413

        val callbackPage: String by lazy {
            checkNotNull(LoopbackListener::class.java.getResource("/desktop-callback.html")).readText()
        }
    }
}
