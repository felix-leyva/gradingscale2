package de.felixlf.gradingscale2

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * An account keeps only its email (#279). On the web the app and its pages ask Google themselves, because Firebase's own
 * page brings the picture also when it asks for the email alone. So every way to that page is forbidden in all their
 * sources, comments included. Android still uses it, but never asks for the profile.
 */
class GoogleScopeTest {
    private val auth = "../data/authFirebase/src"
    private val pages = sources("src/accountWebResources", "js", "html")
    private val webApp = sources("$auth/wasmJsMain", "kt")
    private val firebasePage = listOf(
        "signInWithPopup",
        "reauthenticateWithPopup",
        "linkWithPopup",
        "signInWithRedirect",
        "reauthenticateWithRedirect",
        "linkWithRedirect",
        "GoogleAuthProvider",
        "GetCredentialRequest",
        "addScope(",
        "setScopes(",
    )
    private val scopeValue = Regex("""\bscope\b\W{1,5}([\w ./:]*)""")

    private val androidSource = File("$auth/androidMain/kotlin/de/felixlf/gradingscale2/account/GoogleSignInOrNull.kt")
    private val profileRequests = listOf("GoogleAuthProvider", "\"profile\"", "GetCredentialRequest")

    private fun sources(folder: String, vararg extensions: String) =
        File(folder).walk().filter { it.extension in extensions }.toList()

    private fun List<File>.containing(forbidden: List<String>): Map<String, List<String>> =
        associate { file -> file.name to forbidden.filter { it in file.readText() } }.filterValues { it.isNotEmpty() }

    @Test
    fun `the web app and its pages never open Firebase's own Google page`() {
        assertTrue(pages.any { it.name == "google-signin.js" }, "not the folder of the pages")
        assertTrue(webApp.any { it.name == "JsAccountGateway.kt" }, "not the sources of the web app")

        assertEquals(emptyMap(), (pages + webApp).containing(firebasePage))
    }

    @Test
    fun `the web pages ask Google for the email only`() {
        val scopes = pages.flatMap { page -> scopeValue.findAll(page.readText()).map { it.groupValues[1] } }

        assertEquals(listOf("openid email"), scopes)
    }

    /** Otherwise the test above would not see what it asks for. */
    @Test
    fun `the web app leaves the question to Google to the script of the pages`() {
        assertEquals(emptyMap(), webApp.containing(listOf("accounts.google.com", "openid")))
    }

    @Test
    fun `Android asks Google for the email only`() {
        assertTrue("""setScopes(listOf("email"))""" in androidSource.readText())
        assertEquals(emptyMap(), listOf(androidSource).containing(profileRequests))
    }
}
