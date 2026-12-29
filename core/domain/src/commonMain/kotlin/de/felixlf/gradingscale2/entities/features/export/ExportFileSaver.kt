package de.felixlf.gradingscale2.entities.features.export

/** Why a port: each platform saves in its own way, and screens must not know which. */
interface ExportFileSaver {
    /**
     * Returns, never throws, for cancel and failure.
     *
     * Cancelling the call ends the wait for a dialog, but a write which has started finishes: a half-written file helps
     * nobody.
     */
    suspend fun save(file: ExportFile): ExportSaveResult
}
