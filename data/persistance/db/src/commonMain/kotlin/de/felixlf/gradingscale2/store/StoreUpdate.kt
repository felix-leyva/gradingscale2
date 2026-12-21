package de.felixlf.gradingscale2.store

/** A transform's new snapshot plus a value computed from the same locked read (e.g. what a delete removed). */
internal data class StoreUpdate<R>(
    val data: RubricStoreData,
    val result: R,
)
