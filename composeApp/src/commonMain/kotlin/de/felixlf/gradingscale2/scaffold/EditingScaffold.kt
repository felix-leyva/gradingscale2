package de.felixlf.gradingscale2.scaffold

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import de.felixlf.gradingscale2.uicomponents.adaptive.belowEditingTopBar

/**
 * [PersistentScaffold] of rubric editor, wizard and class. Their coloured title fills the status bar and the sides, so
 * only the bottom is kept free for them. The snackbar is not theirs, so it stays clear of the sides here.
 */
@Composable
internal fun EditingScaffold(
    snackbarHost: @Composable ScaffoldState.() -> Unit = { PersistentSnackbarHost(Modifier.belowEditingTopBar()) },
    content: @Composable ScaffoldState.(PaddingValues) -> Unit,
) = PersistentScaffold(
    snackbarHost = snackbarHost,
    contentWindowInsets = ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Bottom),
    content = content,
)
