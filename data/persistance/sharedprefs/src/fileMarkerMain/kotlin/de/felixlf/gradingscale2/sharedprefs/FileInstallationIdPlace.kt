package de.felixlf.gradingscale2.sharedprefs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.WRITE

internal const val INSTALLATION_ID_FILE_NAME = "installation-id"

/** [folder] is asked for on first use, because finding it can already touch the disk. */
internal class FileInstallationIdPlace(private val folder: () -> Path) : InstallationIdPlace {
    override suspend fun read(): String? = withContext(Dispatchers.IO) {
        try {
            Files.readAllBytes(file()).decodeToString()
        } catch (_: NoSuchFileException) {
            null
        }
    }

    /** Through another file and flushed: half an id after a power cut would make sound data look like a copy. */
    override suspend fun write(id: String) = withContext(Dispatchers.IO) {
        val target = file()
        Files.createDirectories(target.parent)
        val temporary = Files.createTempFile(target.parent, "$INSTALLATION_ID_FILE_NAME.", ".tmp")
        try {
            writeThrough(temporary, id.encodeToByteArray())
            replace(temporary, target)
        } finally {
            Files.deleteIfExists(temporary)
        }
        Unit
    }

    private fun file(): Path = folder().toAbsolutePath().resolve(INSTALLATION_ID_FILE_NAME)

    private fun writeThrough(file: Path, bytes: ByteArray) {
        FileChannel.open(file, WRITE).use { channel ->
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
