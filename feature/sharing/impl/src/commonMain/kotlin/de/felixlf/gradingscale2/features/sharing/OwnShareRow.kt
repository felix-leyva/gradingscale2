package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.mine_kind_rubric
import de.felixlf.gradingscale2.core.ui.resources.mine_kind_scale
import de.felixlf.gradingscale2.core.ui.resources.mine_not_in_search
import de.felixlf.gradingscale2.core.ui.resources.mine_stop
import de.felixlf.gradingscale2.core.ui.resources.mine_stop_cd
import de.felixlf.gradingscale2.core.ui.resources.mine_waiting
import de.felixlf.gradingscale2.core.ui.resources.shared_months
import de.felixlf.gradingscale2.entities.sharing.OwnShare
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.country.Countries
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** Name, what and where it is, whether it still waits, and "Stop". */
@Composable
internal fun OwnShareRow(share: OwnShare, onStop: () -> Unit = {}) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(text = share.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = about(share),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (share.waitsForReview) WaitingLine()
            }
            val stopThis = stringResource(Res.string.mine_stop_cd, share.name)
            TextButton(onClick = onStop, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = stopThis }) {
                Text(stringResource(Res.string.mine_stop))
            }
        }
    }
}

@Composable
private fun about(share: OwnShare): String {
    val kind = stringResource(
        if (share.type == SharedType.Rubrics) Res.string.mine_kind_rubric else Res.string.mine_kind_scale,
    )
    val country = Countries.byCode(share.country)?.name ?: share.country
    val months = stringArrayResource(Res.array.shared_months)
    val date = months.takeIf { it.isNotEmpty() }?.let { dayMonthAndYear(share.createdAt, it) }
    return listOfNotNull(kind, listOfNotNull(country, share.city).joinToString(", "), date).joinToString(" · ")
}

@Composable
private fun WaitingLine() {
    val waiting = stringResource(Res.string.mine_waiting)
    val notInSearch = stringResource(Res.string.mine_not_in_search)
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(waiting) }
            append(" · ")
            append(notInSearch)
        },
        style = MaterialTheme.typography.bodySmall,
    )
}

@Preview(widthDp = 390)
@Composable
private fun OwnShareRowPreview() = AppTheme(darkTheme = false) {
    Surface { OwnShareRow(MySharedPreviewData.waiting) }
}
