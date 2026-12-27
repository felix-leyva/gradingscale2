package de.felixlf.gradingscale2.sync

/** The lines 1 to 6 of the merge table (§7.1); line 0 is [KnownRevisionRule]. */
internal enum class RemoteRowAction {
    /** 1: the server's content replaces the local one. */
    WRITE,

    /** 2: the row and its children go. */
    DELETE,

    /** 3: the local change is kept and sent. For a rubric it is merged into the server's version ([UnsentRowKeeper]). */
    KEEP_LOCAL,

    /** 4: delete wins over a change that was never sent. */
    DELETE_AND_DISCARD,

    /** 5: the tombstone is still to be sent. */
    KEEP_DELETED,

    /** 6: both sides deleted it. */
    SETTLE,
}
