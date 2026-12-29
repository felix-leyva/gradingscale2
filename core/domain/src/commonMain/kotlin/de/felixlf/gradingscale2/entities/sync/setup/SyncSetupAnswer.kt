package de.felixlf.gradingscale2.entities.sync.setup

/** How an answer to a [SyncSetupQuestion] ended. After [AskedAgain] and [NotNow] nothing was written. */
enum class SyncSetupAnswer {
    Done,
    AskedAgain,
    NotNow,
}
