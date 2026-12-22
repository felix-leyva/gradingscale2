package de.felixlf.gradingscale2.features.classes.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics

/** A row that cannot be tapped now is still read as one button with its text, only unavailable. */
internal fun Modifier.disabledButton(): Modifier = semantics(mergeDescendants = true) {
    disabled()
    role = Role.Button
}
