package de.felixlf.gradingscale2.entities.daos

import arrow.core.Option
import de.felixlf.gradingscale2.entities.features.export.DataSnapshot

/** Why: a backup must hold rows the models refuse, so it reads tables, not models. */
interface DataExportDao {
    /**
     * One transaction, so references are consistent. None = read failed; never a partial snapshot.
     *
     * Values are read through typed column mappers: a value which SQLite stored as another type than its column's comes
     * out converted to the column's type.
     */
    suspend fun readSnapshot(): Option<DataSnapshot>
}
