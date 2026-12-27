package de.felixlf.gradingscale2.export

import de.felixlf.gradingscale2.entities.features.export.ExportFile
import de.felixlf.gradingscale2.entities.features.export.ExportFileSaver
import de.felixlf.gradingscale2.entities.features.export.ExportSaveResult
import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.features.export.SavedExportFile
import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlin.js.ExperimentalWasmJsInterop

/** Browsers drop one of two downloads which start in the same moment. */
private const val PAUSE_BETWEEN_DOWNLOADS_MILLIS = 500L

/** Starts downloads. What becomes of them (cancelled, blocked, disk full) a page cannot see. */
internal class WebExportFileSaver : ExportFileSaver {
    override suspend fun save(files: ImmutableList<ExportFile>): ExportSaveResult {
        val started = files.withIndex().takeWhile { (index, file) ->
            if (index > 0) delay(PAUSE_BETWEEN_DOWNLOADS_MILLIS)
            startDownload(file.name, "${file.mimeType};charset=utf-8", file.content)
        }
        return ExportSaveResult(
            saved = started.map { (_, file) -> SavedExportFile(file.name, file.mimeType) }.toImmutableList(),
            place = SavedPlace.Downloads,
            stop = ExportSaveStop.Failed.takeIf { started.size < files.size },
        )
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
