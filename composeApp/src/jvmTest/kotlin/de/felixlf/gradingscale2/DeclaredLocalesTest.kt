package de.felixlf.gradingscale2

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A language offered in the system settings without strings would show English; one with strings and no declaration would
 * not be offered. Desktop and web need no list.
 */
class DeclaredLocalesTest {
    private val stringLanguages = File("../core/ui/src/commonMain/composeResources")
        .listFiles().orEmpty()
        .filter { it.name == "values" || it.name.startsWith("values-") }
        // The unqualified folder holds the English texts.
        .map { it.name.substringAfter("values-", missingDelimiterValue = "en").substringBefore("-") }
        .toSet()

    @Test
    fun `Android offers the languages which have strings`() {
        val config = File("../androidApp/src/main/res/xml/locales_config.xml").readText()

        val declared = Regex("""<locale android:name="([^"-]+)[^"]*"""").findAll(config).map { it.groupValues[1] }.toSet()

        assertEquals(stringLanguages, declared)
    }

    @Test
    fun `iOS offers the languages which have strings`() {
        val plist = File("../iosApp/iosApp/Info.plist").readText()

        val array = plist.substringAfter("<key>CFBundleLocalizations</key>", "").substringBefore("</array>")
        val declared = Regex("""<string>([^<-]+)[^<]*</string>""").findAll(array).map { it.groupValues[1] }.toSet()

        assertEquals(stringLanguages, declared)
    }
}
