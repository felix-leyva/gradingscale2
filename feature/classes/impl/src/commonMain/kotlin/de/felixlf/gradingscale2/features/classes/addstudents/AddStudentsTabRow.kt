package de.felixlf.gradingscale2.features.classes.addstudents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_add_tab_other
import de.felixlf.gradingscale2.core.ui.resources.classes_add_tab_paste
import de.felixlf.gradingscale2.core.ui.resources.classes_add_tabs_cd
import de.felixlf.gradingscale2.entities.features.classes.addstudents.AddStudentsTab
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSegmentedButtonRow
import de.felixlf.gradingscale2.uicomponents.adaptive.isLargeFontScale
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * "Type or paste" / "Other classes": the shared segmented control (OQ-7 A). Phone 48 dp, full width; desktop 40 dp, at
 * most 440 dp below 150 % text (the caller's width limit comes before the control's own fillMaxWidth), full width
 * above. The labels follow the enum order, written out by hand like LevelModeSelector, so a new tab fails here at
 * review rather than silently.
 */
@Composable
internal fun AddStudentsTabRow(tab: AddStudentsTab, isDesktop: Boolean, onSelect: (AddStudentsTab) -> Unit, modifier: Modifier = Modifier) {
    val paste = stringResource(Res.string.classes_add_tab_paste)
    val other = stringResource(Res.string.classes_add_tab_other)
    val labels = remember(paste, other) { persistentListOf(paste, other) }
    AppSegmentedButtonRow(
        labels = labels,
        selectedIndex = tab.ordinal,
        onSelect = { index -> onSelect(AddStudentsTab.entries[index]) },
        groupLabel = stringResource(Res.string.classes_add_tabs_cd),
        // From 150 % text the 440 dp cap would push "Other classes" into the outline: use the dialog's width instead.
        modifier = if (isDesktop && !isLargeFontScale()) modifier.widthIn(max = DESKTOP_MAX_WIDTH) else modifier,
        minHeight = if (isDesktop) 40.dp else 48.dp,
    )
}

private val DESKTOP_MAX_WIDTH = 440.dp

@Composable
private fun AddStudentsTabRowPreview(darkTheme: Boolean, isDesktop: Boolean = false) = AppTheme(darkTheme = darkTheme) {
    Surface(color = if (isDesktop) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AddStudentsTab.entries.forEach { AddStudentsTabRow(tab = it, isDesktop = isDesktop, onSelect = {}) }
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun AddStudentsTabRowLightPreview() = AddStudentsTabRowPreview(darkTheme = false)

@Preview(widthDp = 320, fontScale = 2f)
@Composable
private fun AddStudentsTabRowHugeDarkPreview() = AddStudentsTabRowPreview(darkTheme = true)

@Preview(widthDp = 760)
@Composable
private fun AddStudentsTabRowDesktopPreview() = AddStudentsTabRowPreview(darkTheme = false, isDesktop = true)
