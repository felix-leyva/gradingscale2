package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable

/**
 * [PersistentScaffold] of rubric editor, wizard and class. Their coloured title fills the status bar and the sides, so
 * only the bottom is kept free for them. They show the app's single snackbar host themselves, above their footer.
 */
@Composable
internal fun EditingScaffold(content: @Composable ScaffoldState.(PaddingValues) -> Unit) = PersistentScaffold(
    snackbarHost = {},
    contentWindowInsets = ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Bottom),
    content = content,
)
