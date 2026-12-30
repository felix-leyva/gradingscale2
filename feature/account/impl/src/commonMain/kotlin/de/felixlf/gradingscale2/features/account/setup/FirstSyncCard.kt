package de.felixlf.gradingscale2.features.account.setup

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncNotice
import de.felixlf.gradingscale2.entities.features.account.setup.FirstSyncNoticeCommand
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun FirstSyncCard(
    modifier: Modifier,
    hasNoRubric: Boolean,
    isListEmpty: Boolean,
    onSignIn: () -> Unit,
    content: @Composable () -> Unit,
    viewModel: FirstSyncNoticeViewModel = koinViewModel(),
) {
    val notice by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel, isListEmpty) {
        viewModel.sendCommand(FirstSyncNoticeCommand.Shown)
        onPauseOrDispose {}
    }
    FirstSyncCardContent(modifier, notice, hasNoRubric, isListEmpty, onSignIn, content)
}

/** [content] keeps its place in the tree whichever card shows, so that a list keeps where it was scrolled to. */
@Composable
internal fun FirstSyncCardContent(
    modifier: Modifier,
    notice: FirstSyncNotice,
    hasNoRubric: Boolean,
    isListEmpty: Boolean,
    onSignIn: () -> Unit,
    content: @Composable () -> Unit,
) {
    val isOffer = notice == FirstSyncNotice.SignInOffer && hasNoRubric && isListEmpty
    val getting = (notice as? FirstSyncNotice.Getting)?.takeIf { it.isDownload || isListEmpty }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // The offer and the screen's own text can be taller than a small screen with large text.
        val contentHeight = maxHeight * CONTENT_SHARE
        val scroll = rememberScrollState()
        Column(modifier = if (isOffer) Modifier.fillMaxSize().verticalScroll(scroll) else Modifier.fillMaxSize()) {
            if (isOffer) SignInOfferCard(onSignIn)
            getting?.let { GettingDataCard(it) }
            if (getting != null && isListEmpty) {
                PlaceholderCards()
            } else {
                Box(modifier = if (isOffer) Modifier.height(contentHeight) else Modifier.weight(1f)) { content() }
            }
        }
    }
}

private const val CONTENT_SHARE = 0.6f
