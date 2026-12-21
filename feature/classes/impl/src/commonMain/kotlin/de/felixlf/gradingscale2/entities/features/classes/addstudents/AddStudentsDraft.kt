package de.felixlf.gradingscale2.entities.features.classes.addstudents

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf

/**
 * The window's view-independent state, owned by ClassUIModel (OQ-2 A) inside ClassLocalState, so Load(otherId) drops it
 * with the rest of the class's local state and a finished add can close the window without a UIEvent.
 * [differentPersonRows]: row index → the trimmed name the override was made on (OQ-4 B keeps only unchanged lines).
 * [pickedIds] keeps its picks across filter, search and tab changes (OQ-5 A).
 */
internal data class AddStudentsDraft(
    val isOpen: Boolean = false,
    val tab: AddStudentsTab = AddStudentsTab.TypeOrPaste,
    val pasteText: String = "",
    val differentPersonRows: PersistentMap<Int, String> = persistentMapOf(),
    val query: String = "",
    val filterClassId: String? = null,
    val pickedIds: PersistentSet<String> = persistentSetOf(),
    val isAdding: Boolean = false,
    val hasFailed: Boolean = false,
)
