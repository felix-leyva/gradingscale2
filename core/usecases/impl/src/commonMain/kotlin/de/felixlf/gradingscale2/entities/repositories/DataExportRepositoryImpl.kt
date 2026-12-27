package de.felixlf.gradingscale2.entities.repositories

import arrow.core.Option
import de.felixlf.gradingscale2.entities.daos.DataExportDao
import de.felixlf.gradingscale2.entities.features.export.DataSnapshot

internal class DataExportRepositoryImpl(
    private val dataExportDao: DataExportDao,
) : DataExportRepository {
    override suspend fun readSnapshot(): Option<DataSnapshot> = dataExportDao.readSnapshot()
}
