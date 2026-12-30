package de.felixlf.gradingscale2.entities.sync.store

/** Why a device downloads everything again (#117). The names are stored: never rename one. */
enum class ResyncReason {
    /** The data is a copy of another installation's, or came back from a backup: its unsent changes can be old. */
    OLD_COPY,

    /** The account was restored on the server: its revs say nothing about the ones known here. */
    OTHER_EPOCH,
}
