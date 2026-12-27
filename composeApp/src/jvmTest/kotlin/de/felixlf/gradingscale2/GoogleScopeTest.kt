package de.felixlf.gradingscale2

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * An account keeps only its email (#279). The web SDK's `GoogleAuthProvider` asks Google for the profile, with name and
 * picture, whenever it opens Google's page, so no sign-in may use it for that or ask for the profile itself.
 */
class GoogleScopeTest {
    private val auth = "../data/authFirebase/src"
    private val emailOnly = mapOf(
        "src/accountWebResources/desktop-signin.js" to "addScope('email')",
        "$auth/wasmJsMain/kotlin/de/felixlf/gradingscale2/account/AccountJs.kt" to "addScope('email')",
        "$auth/androidMain/kotlin/de/felixlf/gradingscale2/account/GoogleSignInOrNull.kt" to """setScopes(listOf("email"))""",
    )
    private val profileRequests = listOf("new firebase.auth.GoogleAuthProvider", "addScope('profile')", """"profile"""", "GetCredentialRequest")

    @Test
    fun `no sign-in asks Google for the profile`() {
        val wrong = emailOnly.filter { (path, scope) ->
            val source = File(path).readText()
            scope !in source || profileRequests.any { it in source }
        }

        assertEquals(emptyMap(), wrong)
    }
}
