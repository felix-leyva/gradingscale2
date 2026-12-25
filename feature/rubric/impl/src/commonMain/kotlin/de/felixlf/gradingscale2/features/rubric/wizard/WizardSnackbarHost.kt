package de.felixlf.gradingscale2.features.rubric.wizard

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import de.felixlf.gradingscale2.features.rubric.components.CriteriaTreeLayout
import de.felixlf.gradingscale2.features.rubric.components.PhoneForm
import de.felixlf.gradingscale2.features.rubric.components.currentPhoneForm
import de.felixlf.gradingscale2.uicomponents.adaptive.AppSnackbarHost

/**
 * The app's messages, for the lower edge of the step and not of the screen: Back and Next must work while one is read.
 * On a phone on its side the keyboard leaves room for hardly more than the field, so there a message waits until the
 * keyboard is closed; its time only runs while it is shown.
 */
@Composable
internal fun WizardSnackbarHost(layout: CriteriaTreeLayout, snackbarHostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val coversTheField = currentPhoneForm() == PhoneForm.CompactLow && isKeyboardOpen()
    if (!coversTheField) AppSnackbarHost(layout = layout, snackbarHostState = snackbarHostState, modifier = modifier)
}

/** Changes twice, not on every frame of the sliding keyboard. */
@Composable
private fun isKeyboardOpen(): Boolean {
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    val isOpen by remember(keyboard, density) { derivedStateOf { keyboard.getBottom(density) > 0 } }
    return isOpen
}
