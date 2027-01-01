package de.felixlf.gradingscale2

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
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
        "google-return-app.js",
        "google-signin.js",
        "google-signin-app.js",
        "google-signin-request.js",
        "page-texts.js",
        "delete-account.html",
        "sharing-terms.html",
        "student-data-terms.html",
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

    /** The page opens the app with an address which the manifest and the state of each attempt have to repeat (#279). */
    @Test
    fun `the page for Google's answer and the Android app agree on the way back`() {
        val page = File("src/accountWebResources/google-return-app.js").readText()
        val target = File("../androidApp/src/main/AndroidManifest.xml").readText()
            .substringAfter(".account.GoogleReturnActivity\"").substringBefore("</activity>").substringAfter("<data")
        val attempt = File("../data/authFirebase/src/androidMain/kotlin/de/felixlf/gradingscale2/account/GoogleAttempt.kt").readText()
        val publishedId = File("../gradle/libs.versions.toml").readText().valueOf("""(?m)^androidApplicationId = "([^"]*)"""")
        fun constant(name: String) = page.valueOf("const $name = '([^']*)'")
        fun data(name: String) = target.valueOf("""android:$name="([^"]*)"""")

        assertEquals(publishedId, constant("RELEASED_APP"))
        assertEquals("$publishedId.dev", constant("DEVELOPMENT_APP"))
        assertEquals(constant("APP_TARGET"), data("host") + data("path"))
        assertEquals("https", data("scheme"))
        assertTrue("#Intent;scheme=https;" in page)
        assertTrue("\"${constant("APP_STATE")}\${" in attempt)
    }

    /** The installed apps keep the address, so neither the file nor a part of the page may be renamed (#467). */
    @Test
    fun `the sharing windows lead to parts which their page has`() {
        val link = File("../$SHARING_SOURCES/SharingTermsLink.kt").readText()
        val part = File("../$SHARING_SOURCES/SharingTermsPart.kt").readText()
        val address = link.valueOf("""SHARING_TERMS_URL = "([^"]*)"""")
        val page = File("src/accountWebResources", address.substringAfterLast('/')).readText()
        val anchors = Regex("""Res\.string\.\w+, "([^"]*)"\)""").findAll(part).map { it.groupValues[1] }.toList()
        val languages = File("../core/ui/src/commonMain/composeResources").listFiles().orEmpty()
            .map { it.resolve("strings.xml") }.filter(File::isFile)
            .mapNotNull { Regex("""name="content_language">([^<]*)<""").find(it.readText())?.groupValues?.get(1) }

        assertEquals("https://gradingscale2.web.app/sharing-terms.html", address)
        assertEquals(listOf("", "report-"), anchors)
        assertEquals(setOf("en", "de", "es"), languages.toSet())
        anchors.forEach { anchor ->
            languages.forEach { language -> assertTrue("id=\"$anchor$language\"" in page, "$anchor$language") }
        }
    }

    /** As above, for the window of the first sync and the account panel (#476). */
    @Test
    fun `the link to the terms for students' data leads to parts which their page has`() {
        val link = File("../$ACCOUNT_SOURCES/StudentDataTermsLink.kt").readText()
        val address = link.valueOf("""STUDENT_DATA_TERMS_URL = "([^"]*)"""")
        val page = File("src/accountWebResources", address.substringAfterLast('/')).readText()

        assertEquals("https://gradingscale2.web.app/student-data-terms.html", address)
        listOf("en", "de", "es").forEach { language -> assertTrue("id=\"$language\"" in page, language) }
    }

    private fun String.valueOf(pattern: String): String = assertNotNull(Regex(pattern).find(this), pattern).groupValues[1]

    @Test
    fun `the pages are where the switch can leave them out`() {
        pages.forEach { page -> assertTrue(has(page, File("src/accountWebResources")), page) }
    }

    private companion object {
        const val ACCOUNT_SOURCES = "feature/account/impl/src/commonMain/kotlin/de/felixlf/gradingscale2/features/account/common"
        const val SHARING_SOURCES = "feature/sharing/impl/src/commonMain/kotlin/de/felixlf/gradingscale2/features/sharing"
    }
}
