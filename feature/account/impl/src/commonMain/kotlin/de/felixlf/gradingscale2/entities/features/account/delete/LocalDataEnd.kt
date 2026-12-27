package de.felixlf.gradingscale2.entities.features.account.delete

/** What became of the data on this device. */
internal enum class LocalDataEnd {
    Kept,
    Removed,

    /** It belongs to another account, so nobody was asked. */
    OtherAccounts,
}
