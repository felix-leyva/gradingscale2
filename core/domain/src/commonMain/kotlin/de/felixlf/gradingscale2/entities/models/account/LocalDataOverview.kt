package de.felixlf.gradingscale2.entities.models.account

/** What is stored on this device. [syncedUid] is the account whose online copy this data has; null if it was never synced. */
data class LocalDataOverview(
    val rubrics: Int,
    val classes: Int,
    val students: Int,
    val evaluations: Int,
    val syncedUid: String?,
)
