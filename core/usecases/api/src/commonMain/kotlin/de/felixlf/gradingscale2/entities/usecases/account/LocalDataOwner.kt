package de.felixlf.gradingscale2.entities.usecases.account

enum class LocalDataOwner {
    /** Only then the counts are also those of the online copy. */
    ThisAccount,

    /** Never synced, so there is no online copy that this device knows of. */
    NoAccount,

    /** Neither kept nor removed by this deletion. */
    OtherAccount,
}
