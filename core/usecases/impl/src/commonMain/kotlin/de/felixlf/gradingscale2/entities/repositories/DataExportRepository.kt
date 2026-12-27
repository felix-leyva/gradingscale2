package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.features.export.DataSnapshot

internal interface DataExportRepository {
    /** None = the read failed (DataExportDao). */
    suspend fun readSnapshot(): Option<DataSnapshot>
}
