package de.felixlf.gradingscale2.uicomponents

import androidx.compose.runtime.Composable
import de.felixlf.gradingscale2.core.ui.resources.Res
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_class_label
import de.felixlf.gradingscale2.core.ui.resources.rubric_evaluation_class_named
import org.jetbrains.compose.resources.stringResource

/**
 * "Class 9b" (OQ-10: stored as typed, shown with the boards' prefix); null for a blank name, which is then hidden. A name
 * that already says it ("Class 8B", "Chemistry class") stands alone.
 */
@Composable
fun classText(className: String): String? {
    if (className.isBlank()) return null
    val prefixed = stringResource(Res.string.rubric_evaluation_class_named, className)
    val classWord = stringResource(Res.string.rubric_evaluation_class_label)
    return if (className.containsWord(classWord)) className else prefixed
}

private fun String.containsWord(word: String): Boolean =
    split(*WORD_SEPARATORS).any { it.equals(word, ignoreCase = true) }

private val WORD_SEPARATORS = charArrayOf(' ', '-', '_', '.', ',', ':', '(', ')')
