package de.felixlf.gradingscale2.entities.features.classes.common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * The name writers of one UIModel. A class / student that is opened again while its name is still being written gets the
 * same writer: a second one could write its newer name first and then lose it to the older name still waiting here.
 * Once a writer is done it is never used again, so an old "Not saved" does not show next to the correct stored name.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class NameWriters(
    private val scope: CoroutineScope,
    private val rename: suspend (id: String, name: String) -> Boolean,
) {
    private val writers = mutableMapOf<String, SerializedLatestWriter<String>>()
    private val current = MutableStateFlow<SerializedLatestWriter<String>?>(null)

    /** Of the open class / student; nothing open counts as saved. */
    val status: Flow<NameSaveStatus> = current.flatMapLatest { it?.status ?: flowOf(NameSaveStatus.Saved) }

    /** null = nothing is open any more. The previous writer still drains its last name. */
    fun open(id: String?) {
        writers.values.removeAll { it.status.value != NameSaveStatus.Pending }
        current.value = id?.let { writers.getOrPut(it) { SerializedLatestWriter(scope) { name -> rename(it, name) } } }
    }

    fun submit(name: String) {
        current.value?.submit(name)
    }

    /** [draft] after the database shows [storedName]; uses the status of this moment, [status] can be a step behind. */
    fun settle(draft: NameDraft?, storedName: String): NameDraft? =
        current.value?.let { writer -> draft?.after(storedName, writer.status.value) }
}
