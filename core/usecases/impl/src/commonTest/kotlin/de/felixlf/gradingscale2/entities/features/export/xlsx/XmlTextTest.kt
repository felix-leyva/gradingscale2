package de.felixlf.gradingscale2.entities.features.export.xlsx

import kotlin.test.Test
import kotlin.test.assertEquals

class XmlTextTest {
    @Test
    fun markup_is_escaped_and_quotes_only_in_attributes() {
        assertEquals("a &amp; &lt;b&gt; \"c\" 'd'", XmlText.cell("a & <b> \"c\" 'd'"))
        assertEquals("a &amp; &lt;b&gt; &quot;c&quot; 'd'", XmlText.attribute("a & <b> \"c\" 'd'"))
        assertEquals("&amp;lt;", XmlText.cell("&lt;"))
    }

    @Test
    fun what_xml_cannot_say_becomes_the_replacement_character() {
        listOf('\u0000', '\u0001', '\u000B', '\u001F', '\uFFFE', '\uFFFF').forEach {
            assertEquals("a\uFFFDb", XmlText.cell("a${it}b"), "code ${it.code}")
        }
    }

    @Test
    fun half_a_surrogate_pair_is_replaced_and_a_whole_pair_stays() {
        assertEquals("\uD83D\uDE00", XmlText.cell("\uD83D\uDE00"))
        assertEquals("\uFFFD", XmlText.cell("\uD83D"))
        assertEquals("\uFFFDx", XmlText.cell("\uD83Dx"))
        assertEquals("x\uFFFD", XmlText.cell("x\uDE00"))
        assertEquals("\uFFFD\uD83D\uDE00", XmlText.cell("\uDE00\uD83D\uDE00"))
    }

    @Test
    fun the_characters_at_the_edges_of_what_is_allowed_stay() {
        assertEquals("\t\n \uFFFD", XmlText.cell("\t\n \uFFFD"))
    }

    @Test
    fun line_ends_become_one_line_feed() {
        assertEquals("a\nb\nc\n\nd", XmlText.cell("a\r\nb\rc\n\rd"))
    }

    @Test
    fun what_reads_like_an_escape_is_escaped_itself() {
        assertEquals("_x005F_x0041_", XmlText.cell("_x0041_"))
        assertEquals("_x005F_x00aF_", XmlText.cell("_x00aF_"))
        // Both underscores start one, though the two share nothing.
        assertEquals("_x005F_x0041_x005F_x0042_", XmlText.cell("_x0041_x0042_"))
        // The last underscore of one starts the next.
        assertEquals("_x005F_x0041_x0042", XmlText.cell("_x0041_x0042"))
        assertEquals("_x005F_x005F_x005F_x0041_", XmlText.cell("_x005F_x0041_"))
        listOf("_x00G1_", "_x041_", "_x0041", "x0041_", "_X0041_", "a_b").forEach { assertEquals(it, XmlText.cell(it)) }
    }

    @Test
    fun a_text_is_cut_to_what_a_cell_holds() {
        assertEquals(32_767, XmlText.cell("a".repeat(32_767)).length)
        assertEquals(32_767, XmlText.cell("a".repeat(32_768)).length)
        assertEquals("a".repeat(32_766), XmlText.cell("a".repeat(32_766) + "\uD83D\uDE00"))
        assertEquals("a".repeat(32_765) + "\uD83D\uDE00", XmlText.cell("a".repeat(32_765) + "\uD83D\uDE00"))
    }

    @Test
    fun the_cut_counts_the_text_and_not_what_escaping_adds() {
        assertEquals("&amp;".repeat(32_767), XmlText.cell("&".repeat(32_768)))
    }
}
