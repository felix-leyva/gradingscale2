package de.felixlf.gradingscale2.entities.features.export

/** The date part of an ISO instant such as `2026-12-27T23:59:59Z`, for file names. It is the date in UTC. */
internal fun String.isoDate(): String = substringBefore('T')
