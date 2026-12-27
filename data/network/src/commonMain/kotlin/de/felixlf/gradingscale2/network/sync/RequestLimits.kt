package de.felixlf.gradingscale2.network.sync

/** A batch may be 1 MB, so its limit is long: one which is too short would resend the same batch for ever. */
internal enum class RequestLimits(val requestMillis: Long, val socketMillis: Long) {
    Small(requestMillis = 15_000, socketMillis = 15_000),
    Rows(requestMillis = 120_000, socketMillis = 60_000),
}
