package de.felixlf.gradingscale2.account.browser

import java.net.InetAddress
import java.net.Socket

/** One request as written, so that a test can send any `Host`, which Java's HTTP clients refuse to do. */
internal fun rawHttp(
    port: Int,
    method: String,
    path: String,
    headers: Map<String, String> = mapOf("Host" to "127.0.0.1:$port"),
    body: String = "",
): RawResponse = Socket(InetAddress.getByName("127.0.0.1"), port).use { socket ->
    socket.soTimeout = 5_000
    val head = headers + mapOf("Content-Length" to "${body.encodeToByteArray().size}", "Connection" to "close")
    val request = "$method $path HTTP/1.1\r\n" + head.entries.joinToString("") { "${it.key}: ${it.value}\r\n" } + "\r\n" + body
    socket.getOutputStream().apply {
        write(request.encodeToByteArray())
        flush()
    }
    val response = socket.getInputStream().readBytes().decodeToString()
    val lines = response.substringBefore("\r\n\r\n").split("\r\n")
    RawResponse(
        status = lines.first().split(' ')[1].toInt(),
        headers = lines.drop(1).associate { it.substringBefore(':').lowercase() to it.substringAfter(':').trim() },
        body = response.substringAfter("\r\n\r\n"),
    )
}
