package de.felixlf.gradingscale2.entities.features.sharing

import kotlinx.coroutines.Deferred

/** A publish which was started; it ends whether or not anybody waits. [name] is the typed one, for a snackbar. */
internal data class SharePublication(
    val name: String,
    val outcome: Deferred<ShareOutcome>,
)
