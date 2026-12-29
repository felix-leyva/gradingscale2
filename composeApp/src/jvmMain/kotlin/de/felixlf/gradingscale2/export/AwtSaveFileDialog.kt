package de.felixlf.gradingscale2.export

import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.export_save_dialog_title
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import java.awt.FileDialog
import java.io.File

/** The dialog of the system itself. The Linux one has no parent, so the app window, which is always on top, would hide it. */
internal class AwtSaveFileDialog(
    private val appWindow: AppWindow,
    private val dispatcherProvider: DispatcherProvider,
) : SaveFileDialog {
    override suspend fun invoke(suggestedName: String): File? {
        val title = getString(Res.string.export_save_dialog_title)
        return withContext(dispatcherProvider.main) {
            appWindow.whileNotOnTop { owner ->
                val dialog = FileDialog(owner, title, FileDialog.SAVE)
                dialog.file = suggestedName
                dialog.isVisible = true
                dialog.file?.let { File(dialog.directory, it) }
            }
        }
    }
}
