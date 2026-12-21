package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_other_archived_label
import de.felixlf.gradingscale2.core.ui.resources.classes_other_show_from
import de.felixlf.gradingscale2.entities.features.classes.addstudents.ClassFilterItem
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Desktop class filter (board 63): "SHOW STUDENTS FROM" over one 44 dp pill per class with its count of students not
 * in the open class; archived classes last, marked "(archived)"; the chosen one amber and medium weight (radio group).
 * Scrolls within the height the dialog leaves, so every class stays reachable however many there are; a chosen class
 * below the fold is scrolled into view after the first frame.
 */
@Composable
internal fun ClassFilterList(filters: ImmutableList<ClassFilterItem>, onFilter: (classId: String?) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.width(FILTER_LIST_WIDTH).verticalScroll(rememberScrollState()).selectableGroup()) {
        Text(
            text = stringResource(Res.string.classes_other_show_from),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 8.dp).semantics { heading() },
        )
        filters.forEach { filter -> ClassFilterRow(filter) { onFilter(filter.classId) } }
    }
}

@Composable
private fun ClassFilterRow(filter: ClassFilterItem, onSelect: () -> Unit) {
    val contentColor = if (filter.isSelected) MaterialTheme.rubricColors.onWarningContainer else MaterialTheme.colorScheme.onSurface
    val name = filterLabel(filter)
    // A filter chosen before the window was closed and reopened may sit below the fold of a long list: show it. The
    // effect starts before the first layout, when the row has no size and the request does nothing, so wait one frame.
    val bringIntoView = remember { BringIntoViewRequester() }
    if (filter.isSelected) {
        LaunchedEffect(Unit) {
            withFrameNanos { }
            bringIntoView.bringIntoView()
        }
    }
    FlowRow(
        modifier = Modifier
            .bringIntoViewRequester(bringIntoView)
            .fillMaxWidth()
            .heightIn(min = ROW_MIN_HEIGHT)
            // The one-line pill radius, not 50 %: a name that wraps at large text would have its glyphs cut by the curve.
            .clip(RoundedCornerShape(ROW_MIN_HEIGHT / 2))
            .background(if (filter.isSelected) MaterialTheme.rubricColors.warningContainer else Color.Transparent)
            .selectable(selected = filter.isSelected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (filter.isArchived) stringResource(Res.string.classes_other_archived_label, name) else name,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (filter.isSelected) FontWeight.Medium else FontWeight.Normal,
                fontStyle = if (filter.isNameMissing) FontStyle.Italic else FontStyle.Normal,
            ),
            color = if (filter.isNameMissing) MaterialTheme.colorScheme.error else contentColor,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = filter.count.toString(),
            style = MaterialTheme.typography.bodySmall,
            color = if (filter.isSelected) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val FILTER_LIST_WIDTH = 220.dp
private val ROW_MIN_HEIGHT = 44.dp

@Composable
private fun ClassFilterListPreview(darkTheme: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        ClassFilterList(filters = AddStudentsPreviewData.board63.otherClasses.filters, onFilter = {}, modifier = Modifier.padding(16.dp))
    }
}

@Preview(widthDp = 260)
@Composable
private fun ClassFilterListLightPreview() = ClassFilterListPreview(darkTheme = false)

@Preview(widthDp = 260)
@Composable
private fun ClassFilterListDarkPreview() = ClassFilterListPreview(darkTheme = true)
