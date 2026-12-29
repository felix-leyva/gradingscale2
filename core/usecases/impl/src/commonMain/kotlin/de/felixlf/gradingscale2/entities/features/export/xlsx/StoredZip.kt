package de.felixlf.gradingscale2.entities.features.export.xlsx

private const val LOCAL_HEADER = 0x04034b50
private const val CENTRAL_HEADER = 0x02014b50
private const val END_OF_DIRECTORY = 0x06054b50

/** 2.0, which every reader knows. */
private const val VERSION = 20

/** 1980-01-01, the first date ZIP knows, at 00:00: no clock, so the same parts give the same bytes. */
private const val DATE = 0x0021
private const val TIME = 0

/**
 * A ZIP whose entries are stored as they are: a workbook of one class is small, and common Kotlin cannot compress.
 * Sizes and checksums are in the local headers, so no data descriptor follows an entry.
 */
internal object StoredZip {
    fun of(parts: List<ZipPart>): ByteArray {
        val entries = parts.map(::localEntry)
        val offsets = entries.runningFold(0) { offset, entry -> offset + entry.size }
        val directory = parts.mapIndexed { index, part -> centralEntry(part, offsets[index]) }
        val end = endOfDirectory(parts.size, size = directory.sumOf { it.size }, offset = offsets.last())
        return joined(entries + directory + listOf(end))
    }

    private fun localEntry(part: ZipPart): ByteArray = joined(
        listOf(int(LOCAL_HEADER), short(VERSION), description(part), part.name.encodeToByteArray(), part.content),
    )

    private fun centralEntry(part: ZipPart, offset: Int): ByteArray = joined(
        listOf(
            int(CENTRAL_HEADER),
            short(VERSION), // made by
            short(VERSION), // needed
            description(part),
            short(0), // comment
            short(0), // disk
            short(0), // internal attributes
            int(0), // external attributes
            int(offset),
            part.name.encodeToByteArray(),
        ),
    )

    /** What both headers say alike, from the flags to the length of the extra field. */
    private fun description(part: ZipPart): ByteArray {
        val size = int(part.content.size)
        return joined(
            listOf(
                short(0), // flags
                short(0), // stored
                short(TIME),
                short(DATE),
                int(Crc32.of(part.content)),
                size, // compressed
                size,
                short(part.name.encodeToByteArray().size),
                short(0), // extra field
            ),
        )
    }

    private fun endOfDirectory(count: Int, size: Int, offset: Int): ByteArray = joined(
        listOf(int(END_OF_DIRECTORY), short(0), short(0), short(count), short(count), int(size), int(offset), short(0)),
    )

    private fun short(value: Int) = littleEndian(value, length = 2)

    private fun int(value: Int) = littleEndian(value, length = 4)

    private fun littleEndian(value: Int, length: Int) = ByteArray(length) { (value ushr (it * Byte.SIZE_BITS)).toByte() }

    private fun joined(pieces: List<ByteArray>): ByteArray {
        val offsets = pieces.runningFold(0) { offset, piece -> offset + piece.size }
        val whole = ByteArray(offsets.last())
        pieces.forEachIndexed { index, piece -> piece.copyInto(whole, offsets[index]) }
        return whole
    }
}
