package de.felixlf.gradingscale2.entities.features.rubric.editor

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.models.rubric.Rubric
import de.felixlf.gradingscale2.entities.rubric.RubricMergeReport
import de.felixlf.gradingscale2.entities.rubric.RubricThreeWayMerge
import de.felixlf.gradingscale2.entities.usecases.rubric.CombinedRubric
import de.felixlf.gradingscale2.entities.usecases.rubric.EditedRubricSave
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

/** One stored rubric which saves and looks combine with by the rule of the app. */
internal class FakeRubricStorage(rubric: Rubric) {
    val stored = MutableStateFlow(rubric)
    val saves = mutableListOf<Rubric>()
    val saveGates = ArrayDeque<CompletableDeferred<Unit>>()
    val lookGates = ArrayDeque<CompletableDeferred<Unit>>()
    var failsToSave = false
    var isReadable = true

    /** What sync would send. */
    var onSaved: (Rubric) -> Unit = {}

    var looks = 0
        private set

    suspend fun save(base: Rubric, edited: Rubric): Option<EditedRubricSave> {
        val written = merged(base, edited, stored.value)
        saveGates.removeFirstOrNull()?.await()
        if (failsToSave) return None
        saves += written
        stored.value = written
        onSaved(written)
        return Some(EditedRubricSave(removed = persistentListOf(), notRestored = persistentListOf()))
    }

    suspend fun combine(base: Rubric, edited: Rubric, beforeTyping: Rubric): Option<CombinedRubric> {
        looks++
        val current = stored.value
        lookGates.removeFirstOrNull()?.await()
        if (!isReadable) return None
        val merged = merged(base, edited, current, beforeTyping)
        return Some(CombinedRubric(current, merged, RubricMergeReport.of(base, edited, current, merged, EditorTestFixtures.scales)))
    }

    private fun merged(base: Rubric, edited: Rubric, current: Rubric, beforeTyping: Rubric = base) =
        if (current == base) edited else RubricThreeWayMerge.merge(beforeTyping, edited, current, EditorTestFixtures.scales)
}
