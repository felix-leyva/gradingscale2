package de.felixlf.gradingscale2.entities.features.classes.common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Saves the latest value of an auto-saving field. Exists because RenameClass / RenameStudent are called on every
 * keystroke (use-case contract): writes run one at a time in submit order, so a slow early write can never overwrite a
 * later name; values typed while a write runs are conflated to the newest. On cancellation (UIModel cleared) the
 * running write and the queued newest value are still written under NonCancellable, so the last typed name is never
 * lost. Call [submit] from the owner's main-thread scope.
 */
internal class SerializedLatestWriter<T>(
    private val scope: CoroutineScope,
    private val write: suspend (T) -> Boolean,
) {
    private val queue = Channel<Submission<T>>(Channel.CONFLATED)
    private val mutableStatus = MutableStateFlow(NameSaveStatus.Saved)
    private var latestVersion = 0
    private var consumer: Job? = null

    val status: StateFlow<NameSaveStatus> = mutableStatus.asStateFlow()

    fun submit(value: T) {
        latestVersion++
        mutableStatus.value = NameSaveStatus.Pending
        queue.trySend(Submission(value, latestVersion))
        if (consumer == null) consumer = scope.launch { drain() }
    }

    private suspend fun drain() {
        try {
            for (submission in queue) writeOne(submission)
        } finally {
            withContext(NonCancellable) { queue.tryReceive().getOrNull()?.let { writeOne(it) } }
        }
    }

    private suspend fun writeOne(submission: Submission<T>) {
        val isWritten = withContext(NonCancellable) { write(submission.value) }
        if (submission.version == latestVersion) {
            mutableStatus.value = if (isWritten) NameSaveStatus.Saved else NameSaveStatus.Failed
        }
    }

    private data class Submission<T>(val value: T, val version: Int)
}
