package de.felixlf.gradingscale2.entities.features.rubric.editor

import arrow.core.Either
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_restore_scale_exists_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_restore_scale_failed_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_restored_check_snackbar
import de.felixlf.gradingscale2.core.ui.resources.rubric_editor_scale_restored_snackbar
import de.felixlf.gradingscale2.entities.rubric.RestorableScale
import de.felixlf.gradingscale2.entities.usecases.rubric.RestoreScaleError
import org.jetbrains.compose.resources.StringResource

/** What the teacher is told after "Restore the scale". */
internal object RestoreScaleMessages {
    fun of(result: Either<RestoreScaleError, RestorableScale>): StringResource = result.fold(ifLeft = ::ofError, ifRight = ::ofRestored)

    private fun ofRestored(restored: RestorableScale): StringResource =
        if (restored.isExact) Res.string.rubric_editor_scale_restored_snackbar else Res.string.rubric_editor_scale_restored_check_snackbar

    /** Another try cannot help while a scale with the same ids is stored, so that one has its own words. */
    private fun ofError(error: RestoreScaleError): StringResource = when (error) {
        RestoreScaleError.ScaleExists -> Res.string.rubric_editor_restore_scale_exists_snackbar
        RestoreScaleError.NothingToRestore,
        RestoreScaleError.ReadFailed,
        RestoreScaleError.WriteFailed,
        -> Res.string.rubric_editor_restore_scale_failed_snackbar
    }
}
