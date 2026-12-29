package de.felixlf.gradingscale2.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** The value for [LocalDecimalSeparator], read again after a configuration change (language or region). */
@Composable
fun rememberDeviceDecimalSeparator(): Char {
    val configuration = deviceConfigurationKey()
    return remember(configuration) { normalizedDecimalSeparator(deviceDecimalSeparator()) }
}

/** Changes when the running app may have got another number format: only Android keeps a screen alive through that. */
@Composable
internal expect fun deviceConfigurationKey(): Any
