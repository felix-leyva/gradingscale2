package de.felixlf.gradingscale2.entities.usecases.account

enum class LocalDeletionResult {
    Done,

    /** The data belongs to another account and stays. The deletion ends with this, so it is never asked about again. */
    OtherAccount,

    /** Nothing was removed. It can be tried again. */
    Failed,
}
