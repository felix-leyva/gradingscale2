package de.felixlf.gradingscale2.entities.features.rubric.editor

import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

/** Reports are lost while nobody listens, as in the app. */
internal class FakeEditorSync(override val isOn: Boolean = true) : EditorSync {
    private class Change(val rubricId: String, val deviceId: String)

    private val changes = MutableSharedFlow<Change>(extraBufferCapacity = 64)
    val deviceNames = mutableMapOf("windows" to "Windows", "pixel" to "Pixel 8")
    var notices = setOf<Long>()
    val confirmed = mutableListOf<Set<Long>>()
    var calls = 0
        private set

    fun report(deviceId: String = "windows", rubricId: String = EditorTestFixtures.RUBRIC_ID) {
        changes.tryEmit(Change(rubricId, deviceId))
    }

    override fun changesOf(rubricId: String): Flow<String> {
        calls++
        return changes.filter { it.rubricId == rubricId }.map { it.deviceId }
    }

    override suspend fun combinedNotices(rubricId: String): ImmutableSet<Long> {
        calls++
        return notices.toImmutableSet()
    }

    override suspend fun deviceName(deviceId: String): String? = deviceNames[deviceId]

    override suspend fun confirmNotices(ids: Set<Long>) {
        confirmed += ids
        notices = notices - ids
    }
}
