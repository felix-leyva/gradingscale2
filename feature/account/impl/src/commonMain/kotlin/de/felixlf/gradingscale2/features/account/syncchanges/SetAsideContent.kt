package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_title
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SetAsideSummary
import de.felixlf.gradingscale2.entities.sync.notice.SyncNotice
import de.felixlf.gradingscale2.entities.sync.store.SetAsideGrade
import de.felixlf.gradingscale2.theme.AppTheme
import org.jetbrains.compose.resources.pluralStringResource

/** The grades of one rubric which sync set aside (screen v2 15); it scrolls as a whole, like the list. */
@Composable
internal fun SetAsideContent(
    setAside: SyncNotice.GradesSetAside,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(24.dp),
    onOpenRubric: (rubricId: String) -> Unit = {},
    onKeep: () -> Unit = {},
    onDelete: () -> Unit = {},
) {
    val summary = remember(setAside) { SetAsideSummary(setAside.grades) }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "title", contentType = "title") { SetAsideTitle(setAside.grades.size) }
        item(key = "intro", contentType = "text") { Explanation(setAside.introText(summary)) }
        items(setAside.grades, key = { it.listKey() }, contentType = { "grade" }) { grade ->
            SetAsideGradeCard(grade, summary.namesEvaluations)
        }
        item(key = "again", contentType = "text") { Explanation(setAsideAgainText(summary, setAside.grades.size)) }
        item(key = "actions", contentType = "actions") {
            SetAsideActions(
                gradeCount = setAside.grades.size,
                onOpenRubric = { onOpenRubric(setAside.subject.components.first()) },
                onKeep = onKeep,
                onDelete = onDelete,
            )
        }
    }
}

@Composable
private fun SetAsideTitle(gradeCount: Int) {
    Text(
        text = pluralStringResource(Res.plurals.sync_set_aside_title, gradeCount, gradeCount),
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(bottom = 4.dp).semantics { heading() },
    )
}

@Composable
private fun Explanation(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}

/** By ids, never by names: the list saves the keys of its items. */
private fun SetAsideGrade.listKey(): String = "grade ${grade.key.components.joinToString(" ")}"

@Preview(widthDp = 390)
@Composable
private fun SetAsideContentPreview() = AppTheme(darkTheme = false) {
    Surface { SetAsideContent(previewSetAside(id = 1, isSeen = false)) }
}

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun SetAsideContentLargePreview() = AppTheme(darkTheme = true) {
    Surface { SetAsideContent(previewSetAside(id = 1, isSeen = false, count = 1)) }
}
