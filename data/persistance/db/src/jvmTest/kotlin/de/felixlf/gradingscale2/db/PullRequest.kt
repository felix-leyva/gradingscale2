package de.felixlf.gradingscale2.db

internal data class PullRequest(
    val since: Long,
    val until: Long,
    val limit: Int,
)
