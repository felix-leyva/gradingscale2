package de.felixlf.gradingscale2.entities.daos.export

import arrow.core.Option
import de.felixlf.gradingscale2.Database
import de.felixlf.gradingscale2.ExportQueries
import de.felixlf.gradingscale2.entities.daos.DataExportDao
import de.felixlf.gradingscale2.entities.features.export.DataSnapshot
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.withContext

internal class DataExportDaoImpl(
    private val exportQueries: ExportQueries,
    private val dispatcherProvider: DispatcherProvider,
) : DataExportDao {
    override suspend fun readSnapshot(): Option<DataSnapshot> =
        withContext(dispatcherProvider.io) {
            Option.catch {
                exportQueries.transactionWithResult {
                    DataSnapshot(
                        schemaVersion = Database.Schema.version,
                        tables = (
                            exportQueries.readScaleTables() +
                                exportQueries.readRubricTables() +
                                exportQueries.readShareTables() +
                                exportQueries.readClassTables()
                            ).toImmutableList(),
                    )
                }
            }
        }
}
