package de.felixlf.gradingscale2.export

import arrow.core.Either
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.UUID

/**
 * Writes beside the target and then moves over it, so a failure leaves an older file whole. A symbolic link stays a link:
 * the file it names is the one replaced.
 */
internal fun writeReplacing(target: File, content: ByteArray): Either<ExportSaveStop, Unit> = Either.catch {
    val replaced = target.toPath().let { if (Files.exists(it)) it.toRealPath() else it.toAbsolutePath() }
    // Not createTempFile: its file is for the owner alone, and the saved one would stay so.
    val written = Files.createFile(replaced.resolveSibling(".gradingscale-${UUID.randomUUID()}.tmp"))
    try {
        Files.write(written, content)
        keepPermissions(of = replaced, on = written)
        moveOver(written, replaced)
    } finally {
        Files.deleteIfExists(written)
    }
}.mapLeft { saveStopOf(it, freeBytes = freeBytesIn(target.absoluteFile.parentFile), neededBytes = content.size.toLong()) }

/** Without an older file, or on a file system without POSIX permissions, the new one keeps those it was created with. */
private fun keepPermissions(of: Path, on: Path) {
    Either.catch { Files.setPosixFilePermissions(on, Files.getPosixFilePermissions(of)) }
}

/** Java answers 0 for a folder which is gone, as for a full disk. */
private fun freeBytesIn(folder: File): Long? = folder.takeIf { it.isDirectory }?.usableSpace

private fun moveOver(written: Path, target: Path) {
    try {
        Files.move(written, target, ATOMIC_MOVE, REPLACE_EXISTING)
    } catch (_: AtomicMoveNotSupportedException) {
        Files.move(written, target, REPLACE_EXISTING)
    }
}
