package de.felixlf.gradingscale2.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

// The activity handles "locale" itself (configChanges), so it is not recreated.
@Composable
internal actual fun deviceConfigurationKey(): Any = LocalConfiguration.current
