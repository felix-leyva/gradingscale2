package de.felixlf.gradingscale2.entities.features.rubric.editor

import arrow.core.Either
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Serialises the editor's writes so the database always ends at the latest working copy:
 * - edits within [debounceMillis] collapse into one write, because each write re-syncs the whole aggregate;
 * - writes never overlap (Mutex), and a started write is never cancelled (NonCancellable), so a slow write cannot land
 *   after a newer one and a new edit cannot abort a write half-way;
 * - a copy whose write failed stays dirty; the next submit or [flush] writes it again;
 * - [betweenWrites] keeps writes out while the working copy takes in what is stored, and [replaceUnsaved] keeps the dirty copy
 *   from undoing that;
 * - [flush] lets Back / Duplicate / Use for evaluation wait for the last write before the entry's scope is cancelled;
 *   it finishes also when the system clears the ViewModel meanwhile;
 * - [endWith] lets nothing be written after the rubric was deleted.
 * Coroutines start only from [submit] / [flush], never in init. Confined to the UIModel's single-threaded dispatcher.
 */
internal class RubricAutoSaver(
    private val scope: CoroutineScope,
    private val debounceMillis: Long,
    private val write: suspend (Rubric) -> Boolean,
) {
    private val mutableStatus = MutableStateFlow(SaveStatus.Saved)
    val status: StateFlow<SaveStatus> = mutableStatus.asStateFlow()

    private val writeLock = Mutex()
    private var dirty: Rubric? = null
    private var debounceJob: Job? = null
    private var isEnded = false

    /** Latest-wins: marks [rubric] as the dirty copy and restarts the debounce. */
    fun submit(rubric: Rubric) {
        if (isEnded) return
        dirty = rubric
        mutableStatus.value = SaveStatus.Pending
        debounceJob?.cancel()
        debounceJob = scope.launch {
            delay(debounceMillis)
            withContext(NonCancellable) { writeDirty(untilClean = false) }
        }
    }

    /**
     * Cancels the debounce and writes the dirty copy now (including one whose earlier write failed), after any write in
     * flight; repeats while a newer copy arrived during the write. True only when the last write succeeded and nothing
     * is dirty; false after the first failed write (one attempt per call, no retry loop).
     */
    suspend fun flush(): Boolean {
        debounceJob?.cancel()
        return withContext(NonCancellable) { writeDirty(untilClean = true) }
    }

    /** [action] must not call [flush], which would wait for it. */
    suspend fun <T> betweenWrites(action: suspend () -> T): T = writeLock.withLock { action() }

    /** Also true for a copy whose write failed. */
    fun hasUnsaved(): Boolean = dirty != null

    /** Only inside [betweenWrites]. The copy waits as long as the one it replaces; if none waits, none is written. */
    fun replaceUnsaved(rubric: Rubric) {
        if (dirty != null) dirty = rubric
    }

    /**
     * Runs [delete] after the write in flight, with every other one kept out. Right ends saving for good, because a save
     * would insert the rubric again: the waiting copy is dropped, a later [submit] does nothing and [flush] is true.
     * Left changes nothing: the waiting copy and its debounce stay, so no edit is lost. Finishes also when the ViewModel is
     * cleared. [delete] must not call [flush] or [betweenWrites]: they wait for the same lock.
     */
    suspend fun <E> endWith(delete: suspend () -> Either<E, Unit>): Either<E, Unit> = withContext(NonCancellable) {
        writeLock.withLock { delete().onRight { end() } }
    }

    private fun end() {
        isEnded = true
        dirty = null
        mutableStatus.value = SaveStatus.Saved
    }

    private suspend fun writeDirty(untilClean: Boolean): Boolean = writeLock.withLock { writeNext(untilClean) }

    private tailrec suspend fun writeNext(untilClean: Boolean): Boolean {
        val copy = dirty ?: return finish(succeeded = true, attempted = null)
        val succeeded = write(copy)
        if (succeeded && dirty === copy) dirty = null
        return if (succeeded && untilClean && dirty != null) writeNext(untilClean) else finish(succeeded, copy)
    }

    /** A newer submit that arrived during the write keeps its own pending debounce, so it reads as Pending. */
    private fun finish(succeeded: Boolean, attempted: Rubric?): Boolean {
        mutableStatus.value = when {
            dirty == null -> SaveStatus.Saved
            !succeeded && dirty === attempted -> SaveStatus.Failed
            else -> SaveStatus.Pending
        }
        return succeeded
    }
}
