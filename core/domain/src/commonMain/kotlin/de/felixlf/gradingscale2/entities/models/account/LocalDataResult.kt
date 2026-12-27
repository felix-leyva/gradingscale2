package de.felixlf.gradingscale2.entities.models.account

enum class LocalDataResult {
    Done,

    /** The data on this device belongs to another account than the deleted one. Nothing was changed. */
    OtherAccount,
}
