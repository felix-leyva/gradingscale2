package de.felixlf.gradingscale2.sync

/** Where a pull stands: [basis] is the state its next page has to find. */
internal data class PulledPages(
    val basis: PullBasis,
    val isNews: Boolean,
)
