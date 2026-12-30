package de.felixlf.gradingscale2.sharedprefs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileAlreadyExistsException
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

    override suspend fun create(id: String) = store(id) { temporary, target ->
        try {
            createFrom(temporary, target)
        } catch (_: FileAlreadyExistsException) {
            // The other process was faster, and its id counts
        }
    }

    override suspend fun replace(id: String) = store(id) { temporary, target ->
        try {
            Files.move(temporary, target, ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temporary, target, REPLACE_EXISTING)
        }
    }

    /**
     * A link appears whole and only where nothing is. Where there are no links (Android, some disks), a move looks first and moves
     * then, which leaves a tiny gap.
     */
    private fun createFrom(temporary: Path, target: Path) {
        try {
            Files.createLink(target, temporary)
        } catch (exists: FileAlreadyExistsException) {
            throw exists
        } catch (_: IOException) {
            Files.move(temporary, target)
        } catch (_: UnsupportedOperationException) {
            Files.move(temporary, target)
        }
    }

    /** Through another file and flushed: half an id after a power cut would make sound data look like a copy. */
    private suspend fun store(id: String, put: (temporary: Path, target: Path) -> Unit) = withContext(Dispatchers.IO) {
        val target = file()
        Files.createDirectories(target.parent)
        val temporary = Files.createTempFile(target.parent, "$INSTALLATION_ID_FILE_NAME.", ".tmp")
        try {
            writeThrough(temporary, id.encodeToByteArray())
            put(temporary, target)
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
}
