package de.felixlf.gradingscale2.entities.features.account.setup

import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.daos.LocalDataDao
import de.felixlf.gradingscale2.entities.features.account.common.FakeLocalDataDao
import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview

internal val nothingHere = LocalDataOverview(rubrics = 0, classes = 0, students = 0, evaluations = 0, syncedUid = null)

/** Counts for the card of a new device. */
internal class OverviewDao : LocalDataDao by FakeLocalDataDao() {
    var overview: Option<LocalDataOverview> = Some(nothingHere)

    override suspend fun getOverview() = overview
}
