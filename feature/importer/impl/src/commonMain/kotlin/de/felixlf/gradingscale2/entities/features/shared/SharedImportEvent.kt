package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.ImportedItem

internal sealed interface SharedImportEvent {
    data class Imported(val item: ImportedItem) : SharedImportEvent
}
