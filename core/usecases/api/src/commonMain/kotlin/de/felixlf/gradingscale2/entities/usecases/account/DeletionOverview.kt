package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview

data class DeletionOverview(val counts: LocalDataOverview, val belongsTo: LocalDataOwner)
