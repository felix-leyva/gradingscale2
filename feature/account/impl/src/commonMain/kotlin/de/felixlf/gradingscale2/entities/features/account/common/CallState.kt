package de.felixlf.gradingscale2.entities.features.account.common

/** What a window needs to know to be closed without cutting off a call. */
internal interface CallState {
    val isBusy: Boolean

    /** Not null while a call waits for the browser (desktop); the window then shows only that. */
    val browserCode: String?
}
