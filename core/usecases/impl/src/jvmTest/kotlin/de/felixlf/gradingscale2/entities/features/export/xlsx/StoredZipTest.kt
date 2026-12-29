package de.felixlf.gradingscale2.entities.features.export.xlsx

import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/** Read by the ZIP code of Java, which is not ours. */
class StoredZipTest {
    private val large = ByteArray(200_000) { (it % 251).toByte() }
    private val parts = listOf(
        ZipPart("[Content_Types].xml", "<a/>".encodeToByteArray()),
        ZipPart("empty", ByteArray(0)),
        ZipPart("xl/worksheets/sheet1.xml", large),
    )
    private val zip = StoredZip.of(parts)

    private fun expected() = parts.map { it.name to it.content.toList() }

    @Test
    fun the_entries_are_read_one_after_the_other() {
        val read = ZipInputStream(ByteArrayInputStream(zip)).use { stream ->
            generateSequence { stream.nextEntry }.map { it.name to stream.readBytes().toList() }.toList()
        }

        assertEquals(expected(), read)
    }

    @Test
    fun the_central_directory_names_every_entry_with_its_checksum() {
        val file = File.createTempFile("stored", ".zip").apply {
            deleteOnExit()
            writeBytes(zip)
        }
        ZipFile(file).use { archive ->
            val entries = archive.entries().toList()

            assertEquals(expected(), entries.map { it.name to archive.getInputStream(it).readBytes().toList() })
            assertEquals(parts.map { CRC32().apply { update(it.content) }.value }, entries.map { it.crc })
            assertEquals(parts.map { it.content.size.toLong() }, entries.map { it.size })
            assertEquals(parts.map { it.content.size.toLong() }, entries.map { it.compressedSize })
            assertEquals(List(parts.size) { ZipEntry.STORED }, entries.map { it.method })
            assertEquals(List(parts.size) { "1980-01-01T00:00" }, entries.map { it.timeLocal.toString() })
        }
    }

    @Test
    fun the_same_parts_give_the_same_bytes() {
        assertContentEquals(zip, StoredZip.of(parts))
    }
}
