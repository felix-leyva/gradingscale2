package de.felixlf.gradingscale2

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The web version records no visits (#275) and the privacy policy says nothing about analytics, so no page may load
 * Google's SDK for it again.
 */
class WebAnalyticsTest {
    private val webFolders = System.getProperty("gradingscale.wasmResources").split(File.pathSeparator).map(::File)

    // The template is checked too: a deployment copies it to its firebase-config.js.
    private val pages = (webFolders + File("src/accountWebResources") + File("src/jsMain/resources"))
        .flatMap { folder -> folder.listFiles().orEmpty().filter { it.extension == "html" || it.extension == "template" } }
    private val analyticsSources =
        listOf("firebase-analytics", "firebase.analytics(", "googletagmanager", "google-analytics")

    @Test
    fun `no web page loads Google Analytics`() {
        assertTrue(pages.any { it.name == "index.html" }, "not the folders of the web build: $webFolders")
        assertTrue(pages.any { it.name == "firebase-config.js.template" })

        val loading = pages.filter { page -> page.readText().let { text -> analyticsSources.any { it in text } } }

        assertEquals(emptyList(), loading)
    }
}
