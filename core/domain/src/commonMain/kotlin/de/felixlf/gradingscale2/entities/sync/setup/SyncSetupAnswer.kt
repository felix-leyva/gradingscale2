package de.felixlf.gradingscale2.entities.sync.setup

/** How an answer to a [SyncSetupQuestion] ended. Unless it is [Done], nothing was written on this device. */
enum class SyncSetupAnswer {
    Done,
    AskedAgain,

    /** The answer holds, and another question comes after it: the terms after "replace", the data of both sides after the terms. */
    AnotherQuestion,
    NotNow,
}
