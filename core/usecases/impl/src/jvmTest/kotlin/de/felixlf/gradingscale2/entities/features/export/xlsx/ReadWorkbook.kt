package de.felixlf.gradingscale2.entities.features.export.xlsx

import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/** A workbook as a reader which is not ours takes it apart: the ZIP and XML code of Java. */
internal class ReadWorkbook(bytes: ByteArray) {
    val parts: Map<String, ByteArray> = ZipInputStream(ByteArrayInputStream(bytes)).use { stream ->
        generateSequence { stream.nextEntry }.associate { it.name to stream.readBytes() }
    }

    fun root(part: String): Element = DocumentBuilderFactory.newInstance()
        .apply { isNamespaceAware = true }
        .newDocumentBuilder()
        .parse(ByteArrayInputStream(parts.getValue(part)))
        .documentElement

    fun elements(part: String, name: String): List<Element> = root(part).descendants(name)

    val sharedStrings: List<String> = elements("xl/sharedStrings.xml", "t").map { unescaped(it.textContent) }

    /** By reference such as "B2"; what is not in the sheet is not in the map. */
    val cells: Map<String, Element> = elements("xl/worksheets/sheet1.xml", "c").associateBy { it.getAttribute("r") }

    /** The text of a text cell, null for a number or a missing cell. */
    fun textAt(reference: String): String? = cells[reference]?.takeIf { it.getAttribute("t") == "s" }
        ?.let { sharedStrings[it.textContent.toInt()] }

    /** The value of a number cell, null for a text or a missing cell. */
    fun numberAt(reference: String): String? = cells[reference]?.takeIf { it.getAttribute("t") != "s" }?.textContent

    private fun styleAt(reference: String): Element {
        val index = cells.getValue(reference).getAttribute("s").toInt()
        return elements("xl/styles.xml", "cellXfs").single().descendants("xf")[index]
    }

    /** Null = General. */
    fun formatAt(reference: String): String? {
        val id = styleAt(reference).getAttribute("numFmtId")
        return elements("xl/styles.xml", "numFmt").firstOrNull { it.getAttribute("numFmtId") == id }?.getAttribute("formatCode")
            .also { check(it != null || id == "0") { "unknown format $id" } }
    }

    fun isBoldAt(reference: String): Boolean {
        val font = styleAt(reference).getAttribute("fontId").toInt()
        return elements("xl/styles.xml", "font")[font].descendants("b").isNotEmpty()
    }

    fun sideAt(reference: String): String = styleAt(reference).descendants("alignment").single().getAttribute("horizontal")

    fun applyFlagsAt(reference: String): List<String> =
        listOf("applyNumberFormat", "applyFont", "applyAlignment").map { styleAt(reference).getAttribute(it) }

    private fun Element.descendants(name: String): List<Element> {
        val nodes = getElementsByTagNameNS("*", name)
        return List(nodes.length) { nodes.item(it) as Element }
    }

    /** As spreadsheets read "_xHHHH_" in a text. */
    private fun unescaped(text: String): String =
        Regex("_x([0-9A-Fa-f]{4})_").replace(text) { it.groupValues[1].toInt(16).toChar().toString() }
}
