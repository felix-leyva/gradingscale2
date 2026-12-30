package de.felixlf.gradingscale2.entities.usecases.account

import de.felixlf.gradingscale2.entities.models.account.LocalDataOverview

data class DeletionOverview(
    val counts: LocalDataOverview,
    val belongsTo: LocalDataOwner,
    /** Data of the app that this one replaced. It is in no list and in no number, so a removal must name it. */
    val hasOldAppData: Boolean = false,
)
