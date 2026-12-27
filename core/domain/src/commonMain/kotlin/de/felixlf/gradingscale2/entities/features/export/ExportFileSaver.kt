package de.felixlf.gradingscale2.entities.features.export

import kotlinx.collections.immutable.ImmutableList

/** Why a port: each platform saves in its own way, and screens must not know which. */
interface ExportFileSaver {
    /**
     * Saves in the given order and stops at the first cancel or failure. Returns, never throws, for those.
     *
     * Cancelling the call ends the wait for a dialog and opens no further one, but a write which has started finishes: a
     * half-written file helps nobody.
     */
    suspend fun save(files: ImmutableList<ExportFile>): ExportSaveResult

    /** Only for a [SavedPlace.Folder], which only the desktop returns. */
    suspend fun showInFolder(folder: SavedPlace.Folder) = Unit
}
