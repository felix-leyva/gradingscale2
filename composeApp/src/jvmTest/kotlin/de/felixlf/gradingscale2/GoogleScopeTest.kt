package de.felixlf.gradingscale2

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * An account keeps only its email (#279). The web SDK's `GoogleAuthProvider` asks Google for the profile, with name and
 * picture, whenever it opens Google's page, so no sign-in may use it for that or ask for the profile itself.
 *
 * The web pages go further: they ask Google themselves, because Firebase's own page brings the picture for the email alone
 * too. So every way to that page is forbidden in their whole folder, comments included.
 */
class GoogleScopeTest {
    private val pages = File("src/accountWebResources").walk().filter { it.extension in listOf("js", "html") }.toList()
    private val firebasePage = listOf(
        "signInWithPopup",
        "reauthenticateWithPopup",
        "linkWithPopup",
        "signInWithRedirect",
        "reauthenticateWithRedirect",
        "linkWithRedirect",
        "GoogleAuthProvider",
        "addScope(",
        "setScopes(",
    )
    private val scopeValue = Regex("""\bscope\b\W{1,5}([\w ./:]*)""")

    private val auth = "../data/authFirebase/src"
    private val emailOnly = mapOf(
        "$auth/wasmJsMain/kotlin/de/felixlf/gradingscale2/account/AccountJs.kt" to "addScope('email')",
        "$auth/androidMain/kotlin/de/felixlf/gradingscale2/account/GoogleSignInOrNull.kt" to """setScopes(listOf("email"))""",
    )
    private val profileRequests = listOf(
        "new firebase.auth.GoogleAuthProvider",
        "addScope('profile')",
        "\"profile\"",
        "GetCredentialRequest",
    )

    @Test
    fun `no sign-in asks Google for the profile`() {
        val wrong = emailOnly.filter { (path, scope) ->
            val source = File(path).readText()
            scope !in source || profileRequests.any { it in source }
        }

        assertEquals(emptyMap(), wrong)
    }

    @Test
    fun `the web pages never open Firebase's own Google page`() {
        val wrong = pages.associate { page -> page.name to firebasePage.filter { it in page.readText() } }

        assertEquals(emptyMap(), wrong.filterValues { it.isNotEmpty() })
    }

    @Test
    fun `the web pages ask Google for the email only`() {
        val scopes = pages.flatMap { page -> scopeValue.findAll(page.readText()).map { it.groupValues[1] } }

        assertEquals(listOf("openid email"), scopes)
    }
}
