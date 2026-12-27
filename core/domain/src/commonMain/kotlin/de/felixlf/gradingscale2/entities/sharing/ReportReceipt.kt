package de.felixlf.gradingscale2.entities.sharing

/** The server keeps one report per user and version of an item: a second one, also with another reason, is not stored. */
enum class ReportReceipt { Sent, AlreadyReported }
