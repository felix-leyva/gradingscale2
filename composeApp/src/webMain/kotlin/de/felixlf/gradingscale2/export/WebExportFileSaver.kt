package de.felixlf.gradingscale2.export

import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import kotlin.io.encoding.Base64
import kotlin.js.ExperimentalWasmJsInterop

/** Starts a download. What becomes of it (cancelled, blocked, disk full) a page cannot see. */
internal class WebExportFileSaver : ExportFileSaver {
    override suspend fun save(file: ExportFile): ExportSaveResult =
        if (startDownload(file.name, file.mimeType, Base64.encode(file.content))) {
            ExportSaveResult.Saved(SavedPlace.Downloads)
        } else {
            ExportSaveResult.Stopped(ExportSaveStop.Failed)
        }
}

/**
 * The address is given up late, because some browsers read it only when the teacher has confirmed the download. The bytes
 * come as Base64, because a `js()` function takes no `ByteArray`.
 */
@OptIn(ExperimentalWasmJsInterop::class)
private fun startDownload(name: String, type: String, base64: String): Boolean = js(
    """
    (() => {
        try {
            const bytes = Uint8Array.from(atob(base64), c => c.charCodeAt(0));
            const url = URL.createObjectURL(new Blob([bytes], { type: type }));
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
