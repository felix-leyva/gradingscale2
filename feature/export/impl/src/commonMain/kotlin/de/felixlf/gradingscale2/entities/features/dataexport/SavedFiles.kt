package de.felixlf.gradingscale2.entities.features.dataexport

import de.felixlf.gradingscale2.entities.features.export.SavedPlace
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Everything saved since the window opened, over all attempts. */
internal data class SavedFiles(
    val files: ImmutableList<SavedFile> = persistentListOf(),
    val place: SavedPlace = SavedPlace.Chosen,
) {
    val kinds: Set<ExportKind> = files.map { it.kind }.toSet()

    /** An attempt which saved nothing says nothing about the place either. */
    fun plus(added: List<SavedFile>, place: SavedPlace): SavedFiles =
        if (added.isEmpty()) this else SavedFiles((files + added).sortedBy { it.kind }.toImmutableList(), place)
}
