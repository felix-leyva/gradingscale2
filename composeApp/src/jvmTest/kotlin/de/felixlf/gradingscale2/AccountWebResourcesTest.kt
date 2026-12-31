package de.felixlf.gradingscale2

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Release switch (#225) for the web pages of the account features: files in the usual resource folder reach every web
 * build, so theirs live in one which `build.gradle.kts` adds only with the switch on. It passes the folders here.
 */
class AccountWebResourcesTest {
    private val isSwitchOn = System.getProperty("gradingscale.accountFeatures").toBoolean()
    private val webFolders = System.getProperty("gradingscale.wasmResources").split(File.pathSeparator).map(::File)

    private val pages = listOf(
        "desktop-signin.html",
        "google-return.html",
        "google-return.js",
        "google-signin.js",
        "google-signin-app.js",
        "google-signin-request.js",
        "page-texts.js",
        "delete-account.html",
    )

    private fun has(page: String, folder: File) = folder.resolve(page).isFile

    @Test
    fun `the web build has the account pages only with the switch on`() {
        assertTrue(webFolders.any { it.resolve("index.html").isFile }, "not the folders of the web build: $webFolders")
        pages.forEach { page -> assertEquals(isSwitchOn, webFolders.any { has(page, it) }, page) }
    }

    /** index.html is in every build, so the web app adds the script itself and only with accounts (#279). */
    @Test
    fun `only the sign-in names the script which asks Google`() {
        val signIn = File("../data/authFirebase/src/wasmJsMain/kotlin/de/felixlf/gradingscale2/account/AccountJs.kt").readText()
        val script = File("src/accountWebResources/google-signin-app.js").readText()

        assertTrue("script.src = 'google-signin-app.js'" in signIn)
        assertTrue("window.gradingScaleGoogle = " in script && "window.gradingScaleGoogle.askGoogle(" in signIn)
        assertFalse("google-signin" in File("src/wasmJsMain/resources/index.html").readText())
    }

    @Test
    fun `the pages are where the switch can leave them out`() {
        pages.forEach { page -> assertTrue(has(page, File("src/accountWebResources")), page) }
    }
}
