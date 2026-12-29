package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.runtime.MutableState
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SyncChangesUIState
import de.felixlf.gradingscale2.entities.sync.RowKey
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice

/**
 * Which list of set-aside grades is open, and whether deleting it is being asked. The two states are saved over a
 * rotation or a restart, so they hold ids of notices only: never a name or a grade.
 */
internal class SetAsideSelection(
    private val openId: MutableState<Long?>,
    private val askedId: MutableState<Long?>,
) {
    /** Not saved: it only finds the list again when a new grade has given it a new id. */
    private var rubric: RowKey? = null

    fun open(setAside: SyncNotice.GradesSetAside) {
        follow(setAside)
        askedId.value = null
    }

    fun listIn(uiState: SyncChangesUIState): SyncNotice.GradesSetAside? =
        openId.value?.let { uiState.setAside(noticeId = it, rubric = rubric) }

    /** Keeps the ids of the list which is shown; null: it is gone, and the next one of the rubric does not open itself. */
    fun follow(shown: SyncNotice.GradesSetAside?) {
        openId.value = shown?.id
        rubric = shown?.subject
    }

    fun askToDelete(setAside: SyncNotice.GradesSetAside) {
        askedId.value = setAside.id
    }

    fun cancelDeletion() {
        askedId.value = null
    }

    /** Not for a list with another id: it has grades which the question did not count. */
    fun isAskingToDelete(setAside: SyncNotice.GradesSetAside): Boolean = askedId.value == setAside.id
}
