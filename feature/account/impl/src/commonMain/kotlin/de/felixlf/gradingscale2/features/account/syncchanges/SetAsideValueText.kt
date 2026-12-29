package de.felixlf.gradingscale2.features.account.syncchanges

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_grading_exact_suffix
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_percent
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_unreadable
import de.felixlf.gradingscale2.core.ui.resources.sync_set_aside_unreadable_cd
import de.felixlf.gradingscale2.entities.features.account.syncchanges.SetAsideValue
import org.jetbrains.compose.resources.stringResource

/** The level, with the percentage if the teacher typed one: what has to be entered again. */
@Composable
internal fun SetAsideValueText(value: SetAsideValue, modifier: Modifier = Modifier) {
    val spoken = if (value == SetAsideValue.Unreadable) stringResource(Res.string.sync_set_aside_unreadable_cd) else null
    Text(
        text = value.text(),
        style = MaterialTheme.typography.titleLarge,
        modifier = if (spoken == null) modifier else modifier.semantics { contentDescription = spoken },
    )
}

@Composable
private fun SetAsideValue.text(): String = when (this) {
    is SetAsideValue.Level ->
        exactPercentText?.let { stringResource(Res.string.rubric_grading_exact_suffix, name, it) } ?: name
    is SetAsideValue.Percent -> stringResource(Res.string.sync_set_aside_percent, text)
    SetAsideValue.Unreadable -> stringResource(Res.string.sync_set_aside_unreadable)
}
