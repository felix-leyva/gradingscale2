package de.felixlf.gradingscale2.network.sync

import de.felixlf.gradingscale2.entities.sync.transport.FrozenBatch
import de.felixlf.gradingscale2.entities.sync.transport.PushOutcome
import de.felixlf.gradingscale2.sync.fake.FakeAccountService
import kotlinx.coroutines.runBlocking
import java.io.InputStream
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A server which answers the first request of a connection, then reads the next one whole and closes without an answer,
 * as a committed write whose answer is lost does. Any later connection is refused like a repeated `seq`.
 */
class SyncHttpClientRetryTest {
    private val server = ServerSocket(0)
    private val patches = AtomicInteger()
    private val connections = AtomicInteger()
    private val serving = thread(isDaemon = true) {
        while (!server.isClosed) {
            val socket = runCatching { server.accept() }.getOrNull() ?: break
            val isFirst = connections.incrementAndGet() == 1
            thread(isDaemon = true) { socket.use { if (isFirst) answerThenDrop(it) else refuse(it) } }
        }
    }

    @AfterTest
    fun close() = server.close()

    @Test
    fun aPatchWhoseAnswerIsLostOnAReusedConnectionIsSentOnceAndUnclear() = runBlocking {
        val transport = RtdbSyncTransport(
            provideSyncHttpClient(),
            "http://127.0.0.1:${server.localPort}",
            "teacher",
            "phone",
            FakeAccountService.signedIn("teacher"),
        )
        transport.meta()

        assertEquals(PushOutcome.Unclear, transport.push(FrozenBatch("phone-1", 1, "{}")))
        assertEquals(1, patches.get())
    }

    private fun answerThenDrop(socket: Socket) {
        readRequest(socket.getInputStream())
        answer(socket, "200 OK", keepAlive = true)
        readRequest(socket.getInputStream())
    }

    private fun refuse(socket: Socket) {
        readRequest(socket.getInputStream())
        answer(socket, "401 Unauthorized", keepAlive = false)
    }

    private fun answer(socket: Socket, status: String, keepAlive: Boolean) {
        val connection = if (keepAlive) "keep-alive" else "close"
        val response = "HTTP/1.1 $status\r\nContent-Length: 4\r\nConnection: $connection\r\n\r\nnull"
        socket.getOutputStream().apply {
            write(response.encodeToByteArray())
            flush()
        }
    }

    private fun readRequest(input: InputStream) {
        val head = generateSequence { readLine(input) }.takeWhile { it.isNotEmpty() }.toList()
        if (head.firstOrNull()?.startsWith("PATCH") == true) patches.incrementAndGet()
        val length = head.firstOrNull { it.startsWith("Content-Length", ignoreCase = true) }
        input.readNBytes(length?.substringAfter(':')?.trim()?.toInt() ?: 0)
    }

    private fun readLine(input: InputStream): String? {
        val bytes = generateSequence { input.read().takeIf { it >= 0 && it != '\n'.code } }.toList()
        return bytes.map { it.toByte() }.toByteArray().decodeToString().trimEnd('\r')
    }
}
