package de.felixlf.gradingscale2

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.Base64

/** The two Firebase Auth endpoints the SDK needs, in the shape of the Auth emulator. */
internal class FakeIdentityServer(
    private val projectId: String,
    private val expiresInSeconds: Int = 3600,
) {
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val port: Int
    var signUps = 0
        private set

    init {
        server.createContext("/identitytoolkit.googleapis.com/v1/accounts:signUp") { it.reply(signUpBody()) }
        server.createContext("/securetoken.googleapis.com/v1/token") { it.reply(refreshBody()) }
        server.start()
        port = server.address.port
    }

    fun stop() = server.stop(0)

    private fun signUpBody(): String {
        signUps++
        val uid = "anonymous-uid-$signUps"
        return """{"localId":"$uid","idToken":"${token(uid)}","refreshToken":"first-refresh-token","expiresIn":"$expiresInSeconds"}"""
    }

    private fun refreshBody(): String {
        val uid = "anonymous-uid-1"
        return """{"user_id":"$uid","id_token":"${token(uid)}","refresh_token":"second-refresh-token","expires_in":"3600"}"""
    }

    private fun token(uid: String): String {
        val claims = """{"aud":"$projectId","sub":"$uid"}"""
        return "header.${Base64.getUrlEncoder().withoutPadding().encodeToString(claims.encodeToByteArray())}.signature"
    }

    private fun HttpExchange.reply(body: String) {
        requestBody.readBytes()
        val bytes = body.encodeToByteArray()
        responseHeaders.add("Content-Type", "application/json")
        sendResponseHeaders(200, bytes.size.toLong())
        responseBody.use { it.write(bytes) }
    }
}
