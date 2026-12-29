package de.felixlf.gradingscale2.export

import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import kotlin.js.ExperimentalWasmJsInterop

/** Starts a download. What becomes of it (cancelled, blocked, disk full) a page cannot see. */
internal class WebExportFileSaver : ExportFileSaver {
    override suspend fun save(file: ExportFile): ExportSaveResult =
        if (startDownload(file.name, "${file.mimeType};charset=utf-8", file.content)) {
            ExportSaveResult.Saved(SavedPlace.Downloads)
        } else {
            ExportSaveResult.Stopped(ExportSaveStop.Failed)
        }
}

/** The address is given up late, because some browsers read it only when the teacher has confirmed the download. */
@OptIn(ExperimentalWasmJsInterop::class)
private fun startDownload(name: String, type: String, content: String): Boolean = js(
    """
    (() => {
        try {
            const url = URL.createObjectURL(new Blob([content], { type: type }));
            const link = document.createElement('a');
            link.href = url;
            link.download = name;
            document.body.appendChild(link);
            link.click();
            link.remove();
            setTimeout(() => URL.revokeObjectURL(url), 60000);
            return true;
        } catch (e) {
            return false;
        }
    })()
    """,
)
