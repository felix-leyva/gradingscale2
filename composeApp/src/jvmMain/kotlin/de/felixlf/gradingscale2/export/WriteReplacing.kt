package de.felixlf.gradingscale2.export

import arrow.core.Either
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** Writes beside the target and then moves over it, so a failure leaves an older file whole. */
internal fun writeReplacing(target: File, content: ByteArray): Either<ExportSaveStop, Unit> = Either.catch {
    val folder = target.absoluteFile.parentFile.toPath()
    val written = Files.createTempFile(folder, ".gradingscale", ".tmp")
    try {
        Files.write(written, content)
        moveOver(written, target.toPath())
    } finally {
        Files.deleteIfExists(written)
    }
}.mapLeft { saveStopOf(it, freeBytes = freeBytesIn(target.absoluteFile.parentFile), neededBytes = content.size.toLong()) }

/** Java answers 0 for a folder which is gone, as for a full disk. */
private fun freeBytesIn(folder: File): Long? = folder.takeIf { it.isDirectory }?.usableSpace

private fun moveOver(written: Path, target: Path) {
    try {
        Files.move(written, target, ATOMIC_MOVE, REPLACE_EXISTING)
    } catch (_: AtomicMoveNotSupportedException) {
        Files.move(written, target, REPLACE_EXISTING)
    }
}
