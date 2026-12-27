package de.felixlf.gradingscale2.export

import arrow.core.Either
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.Desktop.Action
import java.io.File

/** Marks the file where the system can, which Java does not do on Windows (JDK-8233994); there the folder opens. */
internal class DesktopFileManager(
    private val appWindow: AppWindow,
    private val dispatcherProvider: DispatcherProvider,
) : FileManager {
    override val canShowFolders: Boolean get() = supports(Action.BROWSE_FILE_DIR) || supports(Action.OPEN)

    override suspend fun showFolderOf(file: File) {
        withContext(dispatcherProvider.main) { appWindow.stepBack() }
        withContext(dispatcherProvider.io) {
            // The folder may be gone by now, and there is nothing the teacher would have to know.
            Either.catch { Desktop.getDesktop().show(file) }
        }
    }

    private fun Desktop.show(file: File) =
        if (supports(Action.BROWSE_FILE_DIR)) browseFileDirectory(file) else open(file.parentFile)

    private fun supports(action: Action): Boolean = Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(action)
}
