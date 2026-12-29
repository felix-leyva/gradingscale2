package de.felixlf.gradingscale2.features.classes.components

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.classes_class_count
import de.felixlf.gradingscale2.core.ui.resources.classes_class_count_after_preposition
import de.felixlf.gradingscale2.core.ui.resources.classes_evaluation_count
import de.felixlf.gradingscale2.core.ui.resources.classes_evaluation_count_after_preposition
import de.felixlf.gradingscale2.core.ui.resources.classes_meta_pair
import de.felixlf.gradingscale2.core.ui.resources.classes_no_evaluations
import de.felixlf.gradingscale2.core.ui.resources.classes_student_count
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * Composable text helpers shared by the classes screens: plural counts and the "a · b" meta lines, so every card,
 * header and navigation item words a count the same way.
 */

@Composable
internal fun studentCountText(count: Int): String = pluralStringResource(Res.plurals.classes_student_count, count, count)

@Composable
internal fun evaluationCountText(count: Int): String = pluralStringResource(Res.plurals.classes_evaluation_count, count, count)

@Composable
internal fun classCountText(count: Int): String = pluralStringResource(Res.plurals.classes_class_count, count, count)

/*
 * The same counts where they follow a preposition: languages with cases need other words there.
 */

@Composable
internal fun evaluationCountAfterPrepositionText(count: Int): String =
    pluralStringResource(Res.plurals.classes_evaluation_count_after_preposition, count, count)

@Composable
internal fun classCountAfterPrepositionText(count: Int): String =
    pluralStringResource(Res.plurals.classes_class_count_after_preposition, count, count)

@Composable
internal fun metaPairText(first: String, second: String): String = stringResource(Res.string.classes_meta_pair, first, second)

/** "7 students · 1 evaluation" / "5 students · no evaluations yet" (phone cards and the class header). */
@Composable
internal fun studentsAndEvaluationsText(studentCount: Int, evaluationCount: Int): String = metaPairText(
    studentCountText(studentCount),
    if (evaluationCount > 0) evaluationCountText(evaluationCount) else stringResource(Res.string.classes_no_evaluations),
)
