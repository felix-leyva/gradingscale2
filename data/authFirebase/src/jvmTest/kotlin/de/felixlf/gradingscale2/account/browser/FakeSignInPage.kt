package de.felixlf.gradingscale2.account.browser

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeout
import java.net.URI
import java.security.KeyFactory
import java.security.SecureRandom
import java.security.spec.MGF1ParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource
import javax.crypto.spec.SecretKeySpec

/** The sign-in page as the app sees it: it is opened with an address and answers over HTTP. */
internal class FakeSignInPage(private val canOpen: Boolean = true) : BrowserOpener {
    private val opened = Channel<URI>(Channel.UNLIMITED)
    val addresses = mutableListOf<URI>()

    override fun open(address: URI): Boolean {
        synchronized(addresses) { addresses += address }
        opened.trySend(address)
        return canOpen
    }

    suspend fun awaitOpened(): URI = withTimeout(10_000) { opened.receive() }

    /** Hands [token] over as the page would after the teacher's "yes". */
    fun answer(address: URI, token: String = "refresh-token-1", state: String = address.parameter("state")): RawResponse =
        post(address, form(address, token, state))

    fun post(address: URI, form: String, origin: String = "http://127.0.0.1:${address.port()}"): RawResponse = rawHttp(
        port = address.port(),
        method = "POST",
        path = "/complete",
        headers = mapOf("Host" to "127.0.0.1:${address.port()}", "Origin" to origin),
        body = form,
    )

    fun form(address: URI, token: String, state: String = address.parameter("state")): String {
        val tokenKey = ByteArray(32).also(SecureRandom()::nextBytes)
        val iv = ByteArray(12).also(SecureRandom()::nextBytes)
        val aes = Cipher.getInstance("AES/GCM/NoPadding")
        aes.init(Cipher.ENCRYPT_MODE, SecretKeySpec(tokenKey, "AES"), GCMParameterSpec(128, iv))
        aes.updateAAD(state.encodeToByteArray())
        val encoded = X509EncodedKeySpec(Base64.getUrlDecoder().decode(address.parameter("key")))
        val rsa = Cipher.getInstance("RSA/ECB/OAEPPadding")
        rsa.init(
            Cipher.ENCRYPT_MODE,
            KeyFactory.getInstance("RSA").generatePublic(encoded),
            OAEPParameterSpec("SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT),
        )
        return "state=$state&key=${base64Url(rsa.doFinal(tokenKey))}&iv=${base64Url(iv)}" +
            "&data=${base64Url(aes.doFinal(token.encodeToByteArray()))}"
    }

    private fun base64Url(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
}
