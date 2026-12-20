package de.felixlf.gradingscale2.features.rubric.components.descriptors

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.theme.rubricColors

private const val GROUP_CONTENT_TYPE = "descriptor-group"
private const val LEAF_CONTENT_TYPE = "descriptor-leaf"
private val CARD_SHAPE = RoundedCornerShape(12.dp)

/**
 * Stateless phone list; LazyColumn items with key + contentType (group header / leaf). Needs a bounded-height slot.
 * [framed] = true (wizard design): own raisedCard frame, "x of y descriptors written" footer, open row highlighted in
 * warningContainer. [framed] = false (RubricTree "Descriptions" view): rows only — no frame, no footer, no open-row
 * highlight. Hosts that own the LazyColumn (the editor, #20) emit the rows with [descriptorListItems] instead.
 */
@Composable
internal fun DescriptorList(
    model: DescriptorEditorModel,
    modifier: Modifier = Modifier,
    openCriterionId: String? = null,
    onLeafClick: (criterionId: String) -> Unit = {},
    framed: Boolean = true,
) {
    if (!framed) {
        DescriptorRows(model = model, openCriterionId = null, onLeafClick = onLeafClick, modifier = modifier)
        return
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DescriptorRows(
            model = model,
            openCriterionId = openCriterionId,
            onLeafClick = onLeafClick,
            modifier = Modifier
                .weight(1f, fill = false)
                .clip(CARD_SHAPE)
                .border(width = 1.dp, color = MaterialTheme.colorScheme.outlineVariant, shape = CARD_SHAPE),
        )
        Text(
            text = descriptorListTotalText(model),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun DescriptorRows(
    model: DescriptorEditorModel,
    openCriterionId: String?,
    onLeafClick: (criterionId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxWidth(), state = rememberLazyListState()) {
        descriptorListItems(model = model, openCriterionId = openCriterionId, onLeafClick = onLeafClick)
    }
}

/**
 * The list's rows as lazy items, for hosts that own the LazyColumn (#20). [rowModifier] decorates each item
 * (index-aware: isFirst / isLast over all emitted items, e.g. levelsCardSegment slices); [dividerAfterLastRow] false
 * stops the last row's divider from doubling a slice border. The defaults reproduce the plain list pixel for pixel.
 */
internal fun LazyListScope.descriptorListItems(
    model: DescriptorEditorModel,
    openCriterionId: String?,
    onLeafClick: (criterionId: String) -> Unit,
    rowModifier: (isFirst: Boolean, isLast: Boolean) -> Modifier = { _, _ -> Modifier },
    dividerAfterLastRow: Boolean = true,
) {
    val groupStarts = model.groups.runningFold(0) { start, group -> start + group.itemCount() }
    val rows = DescriptorRowDecoration(
        lastIndex = groupStarts.last() - 1,
        rowModifier = rowModifier,
        dividerAfterLastRow = dividerAfterLastRow,
    )
    model.groups.forEachIndexed { groupIndex, group ->
        descriptorGroupItems(group, groupStarts[groupIndex], rows, model, openCriterionId, onLeafClick)
    }
}

private fun DescriptorCriterionGroup.itemCount(): Int = leaves.size + if (hasHeader) 1 else 0

private fun LazyListScope.descriptorGroupItems(
    group: DescriptorCriterionGroup,
    firstIndex: Int,
    rows: DescriptorRowDecoration,
    model: DescriptorEditorModel,
    openCriterionId: String?,
    onLeafClick: (criterionId: String) -> Unit,
) {
    if (group.hasHeader) {
        item(key = "group-${group.mainCriterionId}", contentType = GROUP_CONTENT_TYPE) {
            Column(modifier = rows.modifierAt(firstIndex)) {
                DescriptorGroupHeader(group = group, modifier = Modifier.fillMaxWidth())
                if (rows.hasDividerAt(firstIndex)) RowDivider()
            }
        }
    }
    val firstLeafIndex = firstIndex + if (group.hasHeader) 1 else 0
    itemsIndexed(
        items = group.leaves,
        key = { _, row -> "leaf-${row.criterionId}" },
        contentType = { _, _ -> LEAF_CONTENT_TYPE },
    ) { leafIndex, row ->
        val index = firstLeafIndex + leafIndex
        Column(modifier = rows.modifierAt(index)) {
            DescriptorLeafCard(
                row = row,
                isOpen = row.criterionId == openCriterionId,
                compactBars = model.usesCompactBars,
                onClick = { onLeafClick(row.criterionId) },
            )
            if (rows.hasDividerAt(index)) RowDivider()
        }
    }
}

@Composable
private fun RowDivider() = HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun DescriptorListPreview(darkTheme: Boolean, model: DescriptorEditorModel, framed: Boolean) = AppTheme(darkTheme = darkTheme) {
    Surface(color = if (framed) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.rubricColors.raisedCard) {
        DescriptorList(
            model = model,
            openCriterionId = DescriptorPreviewData.ACCENTS_ID,
            framed = framed,
            modifier = Modifier.padding(if (framed) 12.dp else 0.dp).height(760.dp),
        )
    }
}

@Preview(widthDp = 390, heightDp = 800)
@Composable
private fun DescriptorListGermanLightPreview() = DescriptorListPreview(
    darkTheme = false,
    model = DescriptorPreviewData.germanModel,
    framed = true,
)

@Preview(widthDp = 390, heightDp = 800)
@Composable
private fun DescriptorListGermanDarkPreview() = DescriptorListPreview(
    darkTheme = true,
    model = DescriptorPreviewData.germanModel,
    framed = true,
)

@Preview(widthDp = 390, heightDp = 800)
@Composable
private fun DescriptorListPointsUnframedLightPreview() =
    DescriptorListPreview(darkTheme = false, model = DescriptorPreviewData.pointsModel, framed = false)

@Preview(widthDp = 390, heightDp = 800)
@Composable
private fun DescriptorListCustomDarkPreview() = DescriptorListPreview(
    darkTheme = true,
    model = DescriptorPreviewData.customModel,
    framed = true,
)
