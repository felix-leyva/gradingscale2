package de.felixlf.gradingscale2.uicomponents.uitext

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_criteria_name_missing
import org.jetbrains.compose.resources.stringResource

/** The name, or "Name missing". Shared, because rubric and classes both mark blank names and never block them. */
@Composable
fun nameOrMissing(name: String): String = name.ifBlank { stringResource(Res.string.rubric_criteria_name_missing) }
