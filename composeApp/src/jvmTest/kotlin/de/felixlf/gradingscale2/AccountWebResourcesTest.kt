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

    private val pages = listOf(
        "desktop-signin.html",
        "google-return.html",
        "google-return.js",
        "google-signin.js",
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

    @Test
    fun `the pages are where the switch can leave them out`() {
        pages.forEach { page -> assertTrue(has(page, File("src/accountWebResources")), page) }
    }
}
