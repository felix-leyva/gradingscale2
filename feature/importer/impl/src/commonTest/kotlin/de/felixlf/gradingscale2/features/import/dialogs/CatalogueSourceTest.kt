package de.felixlf.gradingscale2.features.import.dialogs

import de.felixlf.gradingscale2.entities.models.remote.GradeScaleDTO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CatalogueSourceTest {
    private fun sourceOf(source: String?, checked: String? = null): CatalogueSource? =
        GradeScaleDTO("IHK", "Germany", emptyList(), source = source, checked = checked).catalogueSource()

    @Test
    fun aPlainHttpsAddress_isShownByItsHost() {
        val hostByAddress = mapOf(
            "https://ihk.de" to "ihk.de",
            "https://www.ihk.de/" to "ihk.de",
            "https://bildung-mv.de/a/b.pdf" to "bildung-mv.de",
            "HTTPS://WWW.IHK.DE/Page" to "ihk.de",
            "https://www2.ihk.de/www." to "www2.ihk.de",
            "https://ihk.de/pr%C3%B6fung?id=1&x=a@b:80#top" to "ihk.de",
        )

        hostByAddress.forEach { (address, host) -> assertEquals(CatalogueSource(address, host, checkedOn = null), sourceOf(address)) }
    }

    @Test
    fun anythingElse_isNotShown() {
        listOf(
            null,
            "",
            "ihk.de",
            "http://ihk.de/",
            "javascript:alert(1)",
            "javascript:alert(1)//https://ihk.de/",
            "https://",
            "https://ihk/",
            "https://.de/",
            "https://ihk.de@evil.example/",
            "HTTPS://ihk.de:secret@evil.example/",
            "https://ihk.de:8443/",
            "https://ihk.de/a b",
            " https://ihk.de/",
            "https://ihk.de/\n",
            "https://ihk.de\\@evil.example/",
        ).forEach { address -> assertNull(sourceOf(address, checked = "2026-12-30"), "address=$address") }
    }

    @Test
    fun aRealDay_isShownWithItsParts() {
        assertEquals(CheckDate("2026", "12", "30"), sourceOf("https://ihk.de/", "2026-12-30")?.checkedOn)
        assertEquals(CheckDate("2028", "02", "29"), sourceOf("https://ihk.de/", "2028-02-29")?.checkedOn)
    }

    @Test
    fun aBadDate_hidesOnlyTheDate() {
        listOf(null, "", "2026-02-30", "2026-13-01", "30.12.2026", "2026-12-30T10:00:00Z", "2026-1-2").forEach { checked ->
            assertEquals(CatalogueSource("https://ihk.de/", "ihk.de", checkedOn = null), sourceOf("https://ihk.de/", checked), "$checked")
        }
    }
}
