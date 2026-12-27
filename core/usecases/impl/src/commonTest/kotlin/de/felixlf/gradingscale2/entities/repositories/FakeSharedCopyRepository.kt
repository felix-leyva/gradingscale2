package de.felixlf.gradingscale2.entities.repositories

import arrow.core.None
import arrow.core.Option
import arrow.core.Some
import de.felixlf.gradingscale2.entities.sharing.CopyScale
import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.SharedCopy
import de.felixlf.gradingscale2.entities.sharing.SharedType
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

/** Keeps the inserted copies; a new scale also appears in [scales], as in the database. */
internal class FakeSharedCopyRepository(private val scales: FakeGradeScaleRepository) : SharedCopyRepository {
    private val stored = MutableStateFlow(persistentListOf<ImportedItem>())
    val copies = mutableListOf<SharedCopy>()
    var insertFails = false
    var readHangs = false

    override val importedItems: Flow<ImmutableList<ImportedItem>>
        get() = if (readHangs) flow { awaitCancellation() } else stored

    override suspend fun insert(copy: SharedCopy): Option<Unit> {
        if (insertFails) return None
        copies += copy
        (copy.scale as? CopyScale.New)?.let {
            scales.addGradeScale(it.scale)
            stored.value = stored.value.add(importedItem(copy, SharedType.GradeScales, it.scale.id, it.sourceShareId.value))
        }
        copy.rubric?.let {
            stored.value = stored.value.add(importedItem(copy, SharedType.Rubrics, it.id, copy.origin.shareId.value))
        }
        return Some(Unit)
    }

    private fun importedItem(copy: SharedCopy, type: SharedType, itemId: String, shareId: String) =
        ImportedItem(type, itemId, shareId, copy.origin.country, copy.origin.city, copy.origin.importedAt)
}
