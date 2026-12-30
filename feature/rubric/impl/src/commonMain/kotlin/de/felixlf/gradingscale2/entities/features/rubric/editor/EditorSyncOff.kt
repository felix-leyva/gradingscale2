package de.felixlf.gradingscale2.entities.features.rubric.editor

import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** With the release switch off. */
internal object EditorSyncOff : EditorSync {
    override val isOn: Boolean = false

    override fun changesOf(rubricId: String): Flow<String> = emptyFlow()

    override suspend fun combinedNotices(rubricId: String): ImmutableSet<Long> = persistentSetOf()

    override suspend fun deviceName(deviceId: String): String? = null

    override suspend fun confirmNotices(ids: Set<Long>) = Unit
}
