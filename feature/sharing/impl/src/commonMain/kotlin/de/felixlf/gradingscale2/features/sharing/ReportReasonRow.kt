package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.report_person_reason_offensive
import de.felixlf.gradingscale2.core.ui.resources.report_person_reason_person
import de.felixlf.gradingscale2.core.ui.resources.report_reason_offensive
import de.felixlf.gradingscale2.core.ui.resources.report_reason_other
import de.felixlf.gradingscale2.core.ui.resources.report_reason_person
import de.felixlf.gradingscale2.core.ui.resources.report_reason_person_hint
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.stringResource

/** The whole card is the radio button. [isAboutPerson] words the reason for who shared an item, not for the item. */
@Composable
internal fun ReportReasonRow(
    reason: ReportReason,
    isSelected: Boolean,
    enabled: Boolean,
    isAboutPerson: Boolean = false,
    onSelect: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isSelected) colors.primaryContainer else colors.surfaceContainerLowest,
        border = if (isSelected) BorderStroke(2.dp, colors.primary) else null,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .selectable(selected = isSelected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = isSelected, onClick = null, enabled = enabled)
            Column {
                Text(text = labelOf(reason, isAboutPerson), style = MaterialTheme.typography.bodyLarge)
                if (reason == ReportReason.Person) {
                    Text(
                        text = stringResource(Res.string.report_reason_person_hint),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun labelOf(reason: ReportReason, isAboutPerson: Boolean): String = stringResource(
    when (reason) {
        ReportReason.Person -> if (isAboutPerson) Res.string.report_person_reason_person else Res.string.report_reason_person
        ReportReason.Offensive -> if (isAboutPerson) Res.string.report_person_reason_offensive else Res.string.report_reason_offensive
        ReportReason.Other -> Res.string.report_reason_other
    },
)

@Preview(widthDp = 390)
@Composable
private fun ReportReasonRowPreview() = AppTheme(darkTheme = false) {
    Surface { ReportReasonRow(ReportReason.Person, isSelected = true, enabled = true) }
}
