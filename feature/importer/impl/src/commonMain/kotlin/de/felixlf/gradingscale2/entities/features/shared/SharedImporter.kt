package de.felixlf.gradingscale2.entities.features.shared

import de.felixlf.gradingscale2.entities.sharing.ImportedItem
import de.felixlf.gradingscale2.entities.sharing.ShareId
import de.felixlf.gradingscale2.entities.usecases.sharing.ImportSharedItemUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** One import at a time, so that a double tap does not make two copies. */
internal class SharedImporter(
    private val scope: CoroutineScope,
    private val importSharedItem: ImportSharedItemUseCase,
) {
    private val current = MutableStateFlow<ImportProgress?>(null)
    val progress: StateFlow<ImportProgress?> = current.asStateFlow()

    fun import(id: ShareId, countryName: String, onImported: suspend (ImportedItem) -> Unit) {
        if (current.value is ImportProgress.Running) return
        current.value = ImportProgress.Running(id)
        scope.launch {
            importSharedItem(id, countryName).fold(
                { current.value = ImportProgress.Failed(id, it) },
                {
                    current.value = null
                    onImported(it)
                },
            )
        }
    }

    fun forgetFailure() {
        if (current.value is ImportProgress.Failed) current.value = null
    }
}
