package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_delete_student
import de.felixlf.gradingscale2.core.ui.resources.classes_delete_student_body
import de.felixlf.gradingscale2.core.ui.resources.classes_delete_student_body_no_class
import de.felixlf.gradingscale2.core.ui.resources.classes_delete_student_body_no_class_unnamed
import de.felixlf.gradingscale2.core.ui.resources.classes_delete_student_body_unnamed
import de.felixlf.gradingscale2.core.ui.resources.classes_delete_student_title
import de.felixlf.gradingscale2.core.ui.resources.classes_delete_student_title_unnamed
import de.felixlf.gradingscale2.core.ui.resources.classes_list_and
import de.felixlf.gradingscale2.entities.features.classes.common.JoinWithAnd
import de.felixlf.gradingscale2.entities.features.classes.students.DeleteConfirmation
import de.felixlf.gradingscale2.features.classes.components.StudentsPreviewData
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.ConfirmContent
import de.felixlf.gradingscale2.uicomponents.uitext.nameOrMissing
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Spec §7: "Delete Lena Hoffmann?" — "Lena Hoffmann is removed from 9b and Spanish club, and their grades in 2
 * evaluations are deleted. To keep the grades, only remove them from a class." In no class, the advice becomes "keep
 * the student". A blank name reads "this student" / "The student" (canvas). Phone: the sheet's body; desktop: dialog.
 */
@Composable
internal fun DeleteStudentConfirm(
    confirmation: DeleteConfirmation,
    layout: AdaptiveLayout,
    isDeleting: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ConfirmContent(
        title = titleText(confirmation.studentName),
        body = bodyText(confirmation),
        confirmLabel = stringResource(Res.string.classes_delete_student),
        layout = layout,
        onConfirm = onConfirm,
        onCancel = onCancel,
        modifier = modifier,
        isConfirmEnabled = !isDeleting,
    )
}

@Composable
private fun titleText(studentName: String): String = if (studentName.isBlank()) {
    stringResource(Res.string.classes_delete_student_title_unnamed)
} else {
    stringResource(Res.string.classes_delete_student_title, studentName)
}

@Composable
private fun bodyText(confirmation: DeleteConfirmation): String {
    val count = confirmation.gradedEvaluationCount
    val name = confirmation.studentName
    // Without a name whole sentences: no language can put "the student" into every place of a sentence.
    return when {
        confirmation.classNames.isEmpty() && name.isBlank() ->
            pluralStringResource(Res.plurals.classes_delete_student_body_no_class_unnamed, count, count)
        confirmation.classNames.isEmpty() ->
            pluralStringResource(Res.plurals.classes_delete_student_body_no_class, count, name, count)
        name.isBlank() -> pluralStringResource(
            Res.plurals.classes_delete_student_body_unnamed,
            count,
            classListText(confirmation.classNames),
            count,
        )
        else -> pluralStringResource(Res.plurals.classes_delete_student_body, count, name, classListText(confirmation.classNames), count)
    }
}

/** "9b", "9b and Spanish club", "9a, 9b and Spanish club". */
@Composable
private fun classListText(classNames: List<String>): String {
    val names = classNames.map { nameOrMissing(it) }
    return JoinWithAnd.parts(names)?.let { stringResource(Res.string.classes_list_and, it.head, it.last) } ?: names.single()
}

@Composable
private fun DeleteStudentConfirmPreview(darkTheme: Boolean, layout: AdaptiveLayout, confirmation: DeleteConfirmation) =
    AppTheme(darkTheme = darkTheme) {
        val colors = MaterialTheme.colorScheme
        Surface(color = if (layout == AdaptiveLayout.Desktop) colors.surfaceContainerHigh else colors.surfaceContainerLow) {
            DeleteStudentConfirm(confirmation = confirmation, layout = layout, isDeleting = false, onConfirm = {}, onCancel = {})
        }
    }

@Preview(widthDp = 360)
@Composable
private fun DeleteStudentConfirmPhoneLightPreview() = DeleteStudentConfirmPreview(
    darkTheme = false,
    layout = AdaptiveLayout.Phone,
    confirmation = StudentsPreviewData.lenaConfirm.deleteConfirmation!!,
)

@Preview(widthDp = 480)
@Composable
private fun DeleteStudentConfirmDesktopDarkPreview() = DeleteStudentConfirmPreview(
    darkTheme = true,
    layout = AdaptiveLayout.Desktop,
    confirmation = StudentsPreviewData.lenaConfirm.deleteConfirmation!!,
)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun DeleteStudentConfirmNoClassHugeFontPreview() = DeleteStudentConfirmPreview(
    darkTheme = false,
    layout = AdaptiveLayout.Phone,
    confirmation = StudentsPreviewData.noClassConfirm.deleteConfirmation!!,
)
