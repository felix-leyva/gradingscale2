package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSnackbarHost
import de.felixlf.gradingscale2.uicomponents.adaptive.KeyboardRoom
import de.felixlf.gradingscale2.uicomponents.adaptive.currentKeyboardRoom

/**
 * The app's messages, for the lower edge of the step and not of the screen: Back and Next must work while one is read.
 * On a phone on its side the keyboard leaves room for hardly more than the field, so there a message waits until the
 * keyboard is closed; its time only runs while it is shown.
 */
@Composable
internal fun WizardSnackbarHost(layout: CriteriaTreeLayout, snackbarHostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val coversTheField = currentKeyboardRoom() != KeyboardRoom.Full
    if (!coversTheField) AppSnackbarHost(layout = layout, snackbarHostState = snackbarHostState, modifier = modifier)
}
