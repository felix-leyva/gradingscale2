package de.felixlf.gradingscale2.entities.features.export

/**
 * [rowCount] does not count the header. The other counts let the screen say that rows lack a result; no row is dropped
 * for that.
 */
data class GradesCsvExport(
    val file: ExportFile,
    val rowCount: Int,
    val notCalculatedCount: Int,
    val unreadableCount: Int,
)
