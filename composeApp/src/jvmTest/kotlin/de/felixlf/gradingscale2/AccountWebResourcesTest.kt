package de.felixlf.gradingscale2

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Release switch (#225) for the web pages of the account features: files in the usual resource folder reach every web
 * build, so theirs live in one which `build.gradle.kts` adds only with the switch on. It passes the folders here.
 */
class AccountWebResourcesTest {
    private val isSwitchOn = System.getProperty("gradingscale.accountFeatures").toBoolean()
    private val webFolders = System.getProperty("gradingscale.wasmResources").split(File.pathSeparator).map(::File)

    private fun hasSignInPage(folder: File) = folder.resolve("desktop-signin.html").isFile

    @Test
    fun `the web build has the desktop sign-in page only with the switch on`() {
        assertTrue(webFolders.any { it.resolve("index.html").isFile }, "not the folders of the web build: $webFolders")
        assertEquals(isSwitchOn, webFolders.any(::hasSignInPage))
    }

    @Test
    fun `the page is where the switch can leave it out`() {
        assertTrue(hasSignInPage(File("src/accountWebResources")))
    }
}
