package de.felixlf.gradingscale2.entities.features.export

import kotlinx.collections.immutable.ImmutableList

/**
 * [saved] is a prefix of the requested files, so partial success needs no case of its own. [stop] null = all were saved.
 * No message or throwable: they can quote paths or content.
 */
data class ExportSaveResult(
    val saved: ImmutableList<SavedExportFile>,
    val place: SavedPlace,
    val stop: ExportSaveStop?,
    /**
     * The file which failed was written over one that had content, or that nobody could tell the size of. It was not
     * deleted, and may be incomplete now.
     */
    val isOlderFileIncomplete: Boolean = false,
)
