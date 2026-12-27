package de.felixlf.gradingscale2

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * An account keeps only its email (#279). The web SDK's `GoogleAuthProvider` asks Google for the profile, with name and
 * picture, whenever it opens Google's page, so neither web page may use it for that.
 */
class GoogleScopeTest {
    private val signInSources = listOf(
        File("src/accountWebResources/desktop-signin.js"),
        File("../data/authFirebase/src/wasmJsMain/kotlin/de/felixlf/gradingscale2/account/AccountJs.kt"),
    )

    @Test
    fun `no web sign-in asks Google for the profile`() {
        assertTrue(signInSources.all { "OAuthProvider('google.com')" in it.readText() })

        val asking = signInSources.filter { "new firebase.auth.GoogleAuthProvider" in it.readText() }

        assertEquals(emptyList(), asking)
    }
}
