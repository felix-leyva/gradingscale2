package de.felixlf.gradingscale2.features.account.delete

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.account_delete_classes
import de.felixlf.gradingscale2.core.ui.resources.account_delete_evaluations
import de.felixlf.gradingscale2.core.ui.resources.account_delete_rubrics
import de.felixlf.gradingscale2.core.ui.resources.account_delete_students
import de.felixlf.gradingscale2.entities.usecases.account.DeletionOverview
import org.jetbrains.compose.resources.pluralStringResource

/** "3 rubrics, 1 class" without what there is none of; null when nothing was made or it is not known. */
@Composable
internal fun DeletionOverview?.countsText(): String? {
    val counts = this?.counts ?: return null
    return listOf(
        Res.plurals.account_delete_rubrics to counts.rubrics,
        Res.plurals.account_delete_classes to counts.classes,
        Res.plurals.account_delete_students to counts.students,
        Res.plurals.account_delete_evaluations to counts.evaluations,
    )
        .filter { (_, count) -> count > 0 }
        .map { (text, count) -> pluralStringResource(text, count, count) }
        .joinToString()
        .ifEmpty { null }
}
