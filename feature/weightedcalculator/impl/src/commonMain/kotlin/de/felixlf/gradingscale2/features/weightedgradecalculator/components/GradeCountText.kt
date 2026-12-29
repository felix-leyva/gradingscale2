package de.felixlf.gradingscale2.features.weightedgradecalculator.components

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.weighted_calculator_grade_count
import org.jetbrains.compose.resources.pluralStringResource

/** The list header and the summary card count the same way. */
@Composable
internal fun gradeCountText(count: Int): String = pluralStringResource(Res.plurals.weighted_calculator_grade_count, count, count)
