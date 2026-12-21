package de.felixlf.gradingscale2.features.classes.students

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.dropUnlessResumed

/** The All students route (phone). Part B: the stub; commit 3 adds its ViewModel, list and student sheet. */
@Composable
internal fun AllStudentsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    AllStudentsPlaceholder(onBack = dropUnlessResumed(block = onBack), modifier = modifier)
}
