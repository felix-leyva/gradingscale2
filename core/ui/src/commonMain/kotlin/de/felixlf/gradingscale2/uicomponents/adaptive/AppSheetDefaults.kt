package de.felixlf.gradingscale2.uicomponents.adaptive

import androidx.compose.ui.unit.dp

object AppSheetDefaults {
    /** Spec §11: a phone sheet is at most screen − 24 dp tall, so the screen behind it stays recognisable. */
    val MinTopInset = 24.dp

    /** The desktop dialog width every rubric dialog was designed at; wider dialogs opt in via AdaptiveModal's maxWidth. */
    val DialogMaxWidth = 440.dp
}
