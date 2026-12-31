package de.felixlf.gradingscale2

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * An account keeps only its email (#279). The app and its pages ask Google themselves, because Firebase's own page brings
 * the picture also when it asks for the email alone, and Android's Google dialog the name too. So every way to those is
 * forbidden in all their sources, comments included.
 */
class GoogleScopeTest {
    private val auth = "../data/authFirebase/src"
    private val pages = sources("src/accountWebResources", "js", "html")
    private val webApp = sources("$auth/wasmJsMain", "kt")
    private val android = sources("$auth/androidMain", "kt")
    private val firebasePage = listOf(
        "signInWithPopup",
        "reauthenticateWithPopup",
        "linkWithPopup",
        "signInWithRedirect",
        "reauthenticateWithRedirect",
        "linkWithRedirect",
        "startActivityForSignInWithProvider",
        "startActivityForReauthenticateWithProvider",
        "startActivityForLinkWithProvider",
        "GoogleAuthProvider",
        "GetCredentialRequest",
        "addScope(",
        "setScopes(",
    )
    private val scopeValue = Regex("""\bscope\b\W{1,5}([\w ./:]*)""")

    /** Kotlin has other things of that name, so here it is only what goes into an address. */
    private val androidScopeValue = Regex("""(?:"scope"\s*(?:to|,)\s*"|\bscope=)([^"&]*)""")

    private fun sources(folder: String, vararg extensions: String) =
        File(folder).walk().filter { it.extension in extensions }.toList()

    private fun List<File>.containing(forbidden: List<String>): Map<String, List<String>> =
        associate { file -> file.path to forbidden.filter { it in file.readText() } }.filterValues { it.isNotEmpty() }

    private fun List<File>.valuesOf(scope: Regex): List<String> =
        flatMap { file -> scope.findAll(file.readText()).map { it.groupValues[1] } }

    @Test
    fun `nobody opens Firebase's own Google page or Android's dialog`() {
        assertTrue(pages.any { it.name == "google-signin.js" }, "not the folder of the pages")
        assertTrue(webApp.any { it.name == "JsAccountGateway.kt" }, "not the sources of the web app")
        assertTrue(android.any { it.name == "GoogleSignInOrNull.kt" }, "not the sources of Android")

        assertEquals(emptyMap(), (pages + webApp + android).containing(firebasePage))
    }

    @Test
    fun `Google is asked for the email only`() {
        assertEquals(listOf("openid email"), pages.valuesOf(scopeValue))
        assertEquals(listOf("openid email"), android.valuesOf(androidScopeValue))
    }

    /** Otherwise the test above would not see what it asks for. */
    @Test
    fun `the web app leaves the question to Google to the script of the pages`() {
        assertEquals(emptyMap(), webApp.containing(listOf("accounts.google.com", "openid")))
    }
}
