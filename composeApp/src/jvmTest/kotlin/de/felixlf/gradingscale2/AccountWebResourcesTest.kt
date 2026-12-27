package de.felixlf.gradingscale2

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Release switch (#225) for the web pages of the account features: files in the usual resource folder reach every web
 * build, so theirs live in one which `build.gradle.kts` adds only with the switch on.
 */
class AccountWebResourcesTest {
    private fun names(folder: String) = File(folder).list().orEmpty().filter { it.startsWith("desktop-signin") }

    @Test
    fun `the desktop sign-in page is not in the folder which every build ships`() {
        assertEquals(emptyList(), names("src/wasmJsMain/resources"))
        assertTrue("desktop-signin.html" in names("src/accountWebResources"))
    }
}
