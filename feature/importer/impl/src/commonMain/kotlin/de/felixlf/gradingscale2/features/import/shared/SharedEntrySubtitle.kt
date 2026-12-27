package de.felixlf.gradingscale2.features.import.shared

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.shared_criteria_count
import de.felixlf.gradingscale2.core.ui.resources.shared_grade_count
import de.felixlf.gradingscale2.core.ui.resources.shared_level_count
import de.felixlf.gradingscale2.core.ui.resources.shared_months
import de.felixlf.gradingscale2.entities.sharing.SharedEntry
import de.felixlf.gradingscale2.entities.sharing.SharedType
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringArrayResource

/** Subject, city, size and month, leaving out what the share does not say. */
@Composable
internal fun SharedEntry.subtitle(): String {
    val size = when (type) {
        SharedType.GradeScales -> listOfNotNull(count?.let { pluralStringResource(Res.plurals.shared_grade_count, it, it) })
        SharedType.Rubrics -> listOfNotNull(
            count?.let { pluralStringResource(Res.plurals.shared_criteria_count, it, it) },
            levelCount?.let { pluralStringResource(Res.plurals.shared_level_count, it, it) },
        )
    }
    val months = stringArrayResource(Res.array.shared_months)
    val date = months.takeIf { it.isNotEmpty() }?.let { monthAndYear(createdAt, it) }
    return (listOfNotNull(subject, city) + size + listOfNotNull(date)).joinToString(" · ")
}
