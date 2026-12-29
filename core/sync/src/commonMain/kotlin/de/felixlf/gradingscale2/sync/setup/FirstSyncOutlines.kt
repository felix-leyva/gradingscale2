package de.felixlf.gradingscale2.sync.setup

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The outline of the last take-over, from the transaction that makes it to whoever watches the first sync. In memory only:
 * after a restart there is none, and the progress is what the database still tells.
 */
internal class FirstSyncOutlines {
    private val last = MutableStateFlow<FirstSyncOutline?>(null)

    fun record(outline: FirstSyncOutline) {
        last.value = outline
    }

    fun of(uid: String): FirstSyncOutline? = last.value?.takeIf { it.uid == uid }
}
