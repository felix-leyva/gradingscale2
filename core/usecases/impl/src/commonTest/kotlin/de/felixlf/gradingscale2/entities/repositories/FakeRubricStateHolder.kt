package de.felixlf.gradingscale2.entities.repositories

import de.felixlf.gradingscale2.entities.models.rubric.Descriptor
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeRubricStateHolder {
    val snapshot = MutableStateFlow(FakeRubricSnapshot())
    var shouldFail = false

    fun reset() {
        snapshot.value = FakeRubricSnapshot()
        shouldFail = false
    }

    fun canonicalizeDescriptors(
        rubricId: String,
        descriptors: List<Descriptor>,
        validLeafIds: Set<String>,
    ): PersistentList<Descriptor> =
        descriptors
            .filter { it.criterionId in validLeafIds }
            .map { it.copy(rubricId = rubricId) }
            .associateBy { it.criterionId to it.levelKey }
            .values
            .sortedWith(compareBy(Descriptor::criterionId, Descriptor::levelKey))
            .toPersistentList()
}
