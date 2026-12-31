package de.felixlf.gradingscale2.feature.rubric.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The editor route's screen. Navigation stays router-owned: the screen reports outcomes and composeApp changes the
 * back stack. [onOpenRubric] opens another rubric in place of this one (Duplicate → the copy), so Back still returns
 * to the list. [onBack] is also used after "Delete rubric" succeeded.
 */
fun interface EditRubricScreenEntry {
    @Composable
    operator fun invoke(
        rubricId: String,
        modifier: Modifier,
        onBack: () -> Unit,
        onOpenRubric: (rubricId: String) -> Unit,
        /**
         * A new evaluation was created with the form over the editor; its first student, or null for a class without
         * students: then the evaluation itself is opened.
         */
        onStartGrading: (evaluationId: String, studentId: String?) -> Unit,
        /** The New class window of the classes feature, see [EvaluationListScreenEntry]. */
        newClassWindow: @Composable (onCreated: (classId: String) -> Unit, onDismiss: () -> Unit) -> Unit,
        /** The sharing feature's window for a rubric, passed in by the app; null shows nothing about sharing. */
        shareWindow: (@Composable (rubricId: String, onDismiss: () -> Unit) -> Unit)?,
    )
}
