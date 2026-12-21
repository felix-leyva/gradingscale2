package de.felixlf.gradingscale2.features.classes.newclass

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_new_source_archived
import de.felixlf.gradingscale2.entities.features.classes.common.CopySourceOption
import de.felixlf.gradingscale2.features.classes.components.studentCountText
import org.jetbrains.compose.resources.stringResource

/** "6 students" / "6 students · archived": the count part of a copy source, shared by the phone list and dropdown. */
@Composable
internal fun copySourceCountText(option: CopySourceOption): String {
    val students = studentCountText(option.studentCount)
    return if (option.isArchived) stringResource(Res.string.classes_new_source_archived, students) else students
}
