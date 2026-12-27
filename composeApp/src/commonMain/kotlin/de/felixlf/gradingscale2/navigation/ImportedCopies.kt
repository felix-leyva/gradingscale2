package de.felixlf.gradingscale2.navigation

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.shared_imported
import de.felixlf.gradingscale2.core.ui.resources.shared_imported_open
import de.felixlf.gradingscale2.feature.importer.api.ImportPart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/**
 * The way from Import to a copy. It outlives the Import tab, which is dropped as soon as the app leaves it: the snackbar
 * and the scale to select are kept here.
 */
internal class ImportedCopies(
    private val appNavController: AppNavController,
    private val snackbarHostState: SnackbarHostState,
    private val scope: CoroutineScope,
) {
    /** For Grades List, which keeps its own selection and has to be asked. */
    var scaleToShow: String? by mutableStateOf(null)
        private set

    fun onImported(part: ImportPart, itemId: String) {
        show(part, itemId)
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = getString(Res.string.shared_imported),
                // A grade scale is on screen already.
                actionLabel = getString(Res.string.shared_imported_open).takeIf { part == ImportPart.Rubrics },
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) appNavController.openCopy(itemId)
        }
    }

    fun onOpenCopy(part: ImportPart, itemId: String) = when (part) {
        ImportPart.GradeScales -> show(part, itemId)
        // A tap on another tab in the same frame wins, as it does for a grade scale.
        ImportPart.Rubrics -> appNavController.whileOnTop(Destinations.GradeImporter) { openCopy(itemId) }
    }

    fun onScaleShown() {
        scaleToShow = null
    }

    private fun show(part: ImportPart, itemId: String) {
        if (appNavController.showCopies(part) && part == ImportPart.GradeScales) scaleToShow = itemId
    }
}
