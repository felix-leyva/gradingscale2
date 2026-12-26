package de.felixlf.gradingscale2.secrets

import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.FileAttribute
import java.nio.file.attribute.PosixFilePermissions

internal object OwnerOnlyFiles {
    private val ownerOnly: Array<FileAttribute<*>> =
        if ("posix" in FileSystems.getDefault().supportedFileAttributeViews()) {
            arrayOf(PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
        } else {
            emptyArray()
        }

    /** Null only when the file is confirmed absent; any other failure throws, so it is never taken for "nothing stored". */
    fun readOrNull(file: Path): ByteArray? = try {
        Files.readAllBytes(file)
    } catch (_: NoSuchFileException) {
        null
    }

    /** Readers see the old or the new content, never a half written file. */
    fun write(file: Path, bytes: ByteArray) {
        val folder = Files.createDirectories(file.toAbsolutePath().parent)
        val temporary = Files.createTempFile(folder, "${file.fileName}.", ".tmp", *ownerOnly)
        try {
            writeThrough(temporary, bytes)
            replace(temporary, file)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    private fun writeThrough(file: Path, bytes: ByteArray) {
        FileChannel.open(file, StandardOpenOption.WRITE).use { channel ->
            val buffer = ByteBuffer.wrap(bytes)
            while (buffer.hasRemaining()) channel.write(buffer)
            channel.force(true)
        }
    }

    private fun replace(source: Path, target: Path) {
        try {
            Files.move(source, target, ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source, target, REPLACE_EXISTING)
        }
    }
}
