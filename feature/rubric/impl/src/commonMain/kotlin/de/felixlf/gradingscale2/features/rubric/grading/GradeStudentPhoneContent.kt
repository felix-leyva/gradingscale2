package de.felixlf.gradingscale2.features.rubric.grading

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentCommand
import de.felixlf.gradingscale2.entities.features.rubric.grading.GradeStudentUIState
import de.felixlf.gradingscale2.features.rubric.components.PhoneForm
import de.felixlf.gradingscale2.features.rubric.components.currentPhoneForm
import de.felixlf.gradingscale2.theme.AppTheme

private const val CONTEXT_KEY = "context"
private const val LEVEL_GONE_KEY = "levelGone"

/**
 * Stateless phone grading screen (boards 3 and 32): header, one grey card per main criterion, the result bar, and the
 * app's single snackbar host above the bar. Insets as in EvaluationContent: the entry's scaffold padding already holds
 * the system bars, so neither this Scaffold nor the bar adds them again. Loading, deleted evaluation, unknown student,
 * missing rubric or scale and a rubric without criteria show one centred message under the header and no bar. In a
 * compact [PhoneForm] the header and the bar shrink, and what they leave out is the first item of the list.
 */
@Composable
internal fun GradeStudentPhoneContent(
    uiState: GradeStudentUIState,
    onCommand: (GradeStudentCommand) -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val form = currentPhoneForm()
    // Known only once the compact header has measured the name.
    var isNameCut by remember { mutableStateOf(false) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            if (form.isCompact) {
                GradingCompactHeader(uiState = uiState, onCommand = onCommand, onBack = onBack, onNameCut = { isNameCut = it })
            } else {
                GradingPhoneHeader(uiState = uiState, onCommand = onCommand, onBack = onBack)
            }
        },
        bottomBar = { ResultBar(uiState, form, onOpen = { onCommand(GradeStudentCommand.OpenCalculationSheet) }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when {
                uiState.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                uiState.showsGrading -> CriteriaList(uiState, form, isNameCut, onCommand)
                form.isCompact -> CompactStateMessage(uiState, isNameCut, onCommand)
                else -> GradingStateMessage(uiState, Modifier.align(Alignment.Center))
            }
        }
    }
    GradingSheets(uiState = uiState, onCommand = onCommand)
}

@Composable
private fun ResultBar(uiState: GradeStudentUIState, form: PhoneForm, onOpen: () -> Unit) {
    val result = uiState.result?.takeIf { uiState.showsGrading } ?: return
    if (form.isCompact) {
        GradingCompactResultBar(result, uiState.saveStatus, isLowWindow = form == PhoneForm.CompactLow, onOpen = onOpen)
    } else {
        GradingResultBar(result, uiState.saveStatus, onOpen = onOpen, syncWord = uiState.shownSyncWord)
    }
}

/** Scrolls, because the message and what the compact header leaves out can be taller than a low window. */
@Composable
private fun CompactStateMessage(uiState: GradeStudentUIState, isNameCut: Boolean, onCommand: (GradeStudentCommand) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (uiState.studentName != null || uiState.canSwitchStudent) GradingContextItem(uiState, onCommand, showsName = isNameCut)
        GradingStateMessage(uiState)
    }
}

@Composable
private fun CriteriaList(
    uiState: GradeStudentUIState,
    form: PhoneForm,
    isNameCut: Boolean,
    onCommand: (GradeStudentCommand) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Always there, empty in the normal form: a list at its top then stays there when turning the phone adds the context.
        item(key = CONTEXT_KEY, contentType = CONTEXT_KEY) {
            if (form.isCompact) {
                GradingContextItem(uiState, onCommand, Modifier.padding(top = 12.dp), showsName = isNameCut)
            }
        }
        items(uiState.criteria, key = { it.criterionId }, contentType = { "criterion" }) { item ->
            GradingCriterionCard(item = item, onOpenLeaf = { onCommand(GradeStudentCommand.OpenLevelSheet(it)) })
        }
        uiState.levelGoneNote?.let { note ->
            item(key = LEVEL_GONE_KEY, contentType = LEVEL_GONE_KEY) {
                GradingLevelGoneNoteText(note, Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

@Composable
private fun GradeStudentPhoneContentPreview(darkTheme: Boolean, uiState: GradeStudentUIState) = AppTheme(darkTheme = darkTheme) {
    GradeStudentPhoneContent(uiState = uiState, onCommand = {}, onBack = {}, snackbarHostState = remember { SnackbarHostState() })
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPhoneLenaPreview() = GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradingPreviewData.lena)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPhoneLenaDarkPreview() = GradeStudentPhoneContentPreview(darkTheme = true, uiState = GradingPreviewData.lena)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPhoneAnnaFinalPreview() = GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradingPreviewData.anna)

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun GradeStudentPhoneNothingGradedPreview() = GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradingPreviewData.paul)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPhoneLoadingPreview() = GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradeStudentUIState.Loading)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPhoneUnavailableDarkPreview() =
    GradeStudentPhoneContentPreview(darkTheme = true, uiState = GradingPreviewData.unavailable)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPhoneNoCriteriaPreview() =
    GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradingPreviewData.noCriteria)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPhoneStudentMissingPreview() =
    GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradingPreviewData.studentMissing)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPhoneLevelGonePreview() =
    GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradingPreviewData.levelGone)

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun GradeStudentPhoneLevelGoneDarkPreview() =
    GradeStudentPhoneContentPreview(darkTheme = true, uiState = GradingPreviewData.levelGone)

@Preview(widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun GradeStudentPhoneLevelGoneHugeFontPreview() =
    GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradingPreviewData.levelGone)

@Preview(widthDp = 390, heightDp = 844, fontScale = 1.3f)
@Composable
private fun GradeStudentPhoneLargeFontPreview() = GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradingPreviewData.lena)

@Preview(widthDp = 320, heightDp = 640, fontScale = 2f)
@Composable
private fun GradeStudentPhoneHugeFontPreview() = GradeStudentPhoneContentPreview(darkTheme = false, uiState = GradingPreviewData.lena)

@Preview(widthDp = 640, heightDp = 360)
@Composable
private fun GradeStudentPhoneLowWindowDarkPreview() = GradeStudentPhoneContentPreview(darkTheme = true, uiState = GradingPreviewData.lena)
