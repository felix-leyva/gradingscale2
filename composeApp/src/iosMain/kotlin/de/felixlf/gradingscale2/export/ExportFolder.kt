package de.felixlf.gradingscale2.export

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileWriteNoPermissionError
import platform.Foundation.NSFileWriteOutOfSpaceError
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.writeToURL

/** Where the file for the share sheet lies; [TemporaryExports] says how long. One instance per process. */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal class ExportFolder(
    private val dispatcherProvider: DispatcherProvider,
) {
    private val folder = NSURL.fileURLWithPath(NSTemporaryDirectory(), isDirectory = true).URLByAppendingPathComponent("export")!!
    private val copies = TemporaryExports(deleteAll = { NSFileManager.defaultManager.removeItemAtURL(folder, error = null) })

    suspend fun deleteLeftoversOfEarlierProcess() = withContext(dispatcherProvider.io) { copies.deleteLeftoversOfEarlierProcess() }

    /** Finishes also when the window is gone meanwhile. */
    suspend fun deleteUnlessTaken(stop: ExportSaveStop?) = withContext(NonCancellable + dispatcherProvider.io) {
        copies.deleteUnlessTaken(stop)
    }

    suspend fun write(file: ExportFile): Either<ExportSaveStop, NSURL> = withContext(dispatcherProvider.io) {
        copies.replaceAll {
            NSFileManager.defaultManager.createDirectoryAtURL(folder, withIntermediateDirectories = true, attributes = null, error = null)
            val url = folder.URLByAppendingPathComponent(file.name)!!
            write(file, url)?.left() ?: url.right()
        }
    }

    /** Null = written. */
    private fun write(file: ExportFile, url: NSURL): ExportSaveStop? = memScoped {
        val error = alloc<ObjCObjectVar<NSError?>>()
        val isWritten = NSString.create(string = file.content)
            .writeToURL(url, atomically = true, encoding = NSUTF8StringEncoding, error = error.ptr)
        if (isWritten) null else saveStopOf(error.value)
    }

    private fun saveStopOf(error: NSError?): ExportSaveStop = when (error?.code) {
        NSFileWriteOutOfSpaceError -> ExportSaveStop.NoSpace
        NSFileWriteNoPermissionError -> ExportSaveStop.NoPermission
        else -> ExportSaveStop.Failed
    }
}
