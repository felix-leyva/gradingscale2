package de.felixlf.gradingscale2.features.sharing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.felixlf.gradingscale2.entities.features.sharing.MySharedUIState
import de.felixlf.gradingscale2.entities.features.sharing.ReportUIState
import de.felixlf.gradingscale2.entities.features.sharing.ShareBlocker
import de.felixlf.gradingscale2.entities.features.sharing.ShareDetails
import de.felixlf.gradingscale2.entities.features.sharing.ShareNotice
import de.felixlf.gradingscale2.entities.features.sharing.ShareUIState
import de.felixlf.gradingscale2.entities.sharing.ReportReason
import de.felixlf.gradingscale2.entities.sharing.ShareProblem
import de.felixlf.gradingscale2.entities.sharing.SharedTextPlace
import de.felixlf.gradingscale2.entities.sharing.SharedType
import de.felixlf.gradingscale2.entities.sharing.SharingError
import de.felixlf.gradingscale2.feature.sharing.api.ModerationTarget
import de.felixlf.gradingscale2.theme.AppTheme
import de.felixlf.gradingscale2.tools.preview.ComposePreviewRenderer
import de.felixlf.gradingscale2.tools.preview.PreviewRenderConfig
import de.felixlf.gradingscale2.uicomponents.adaptive.AdaptiveLayout
import java.util.Locale
import kotlin.test.Test

/** PNGs of the share window's states; renders only when PREVIEW_OUTPUT_DIR is set. */
class SharePreviewRenderTest {
    private val states: Map<String, ShareUIState> = mapOf(
        "22-rubric-form" to SharePreviewData.rubricForm(),
        "23-not-signed-in" to SharePreviewData.rubricForm(notice = ShareNotice.SignedOut),
        "24-offline" to SharePreviewData.rubricForm(error = SharingError.Unreachable),
        "form-sending" to SharePreviewData.rubricForm(isSending = true),
        "form-blocked-word" to SharePreviewData.rubricForm(error = SharingError.BlockedWord("Shit", SharedTextPlace.Rubric)),
        "form-expired" to SharePreviewData.rubricForm(notice = ShareNotice.SignInExpired),
        "form-subject-too-long" to SharePreviewData.rubricForm(error = SharingError.Invalid(ShareProblem.Subject)),
        "form-too-soon" to SharePreviewData.rubricForm(error = SharingError.TooSoon),
        "21-scale-form-no-country" to ShareUIState.Form(
            itemName = "German grades 1–6",
            isRubric = false,
            details = ShareDetails(name = "German grades 1–6"),
        ),
        "25-online" to ShareUIState.Done("Oral exam, year 9", "DE", isRubric = true, waitsForReview = false),
        "43-waits-for-review" to ShareUIState.Done("Oral exam, year 9", "DE", isRubric = true, waitsForReview = true),
        "blocked-draft" to ShareUIState.Blocked(ShareBlocker.Draft),
        "11-rules-before-share" to ShareUIState.Rules(hasChanged = false, form = SharePreviewData.rubricForm()),
    )

    private val managing: Map<String, @Composable () -> Unit> = mapOf(
        "32-my-shared-items" to { MySharedContent(MySharedPreviewData.loaded) },
        "my-shared-loading" to { MySharedContent(MySharedUIState.Loading) },
        "my-shared-empty" to { MySharedContent(MySharedPreviewData.empty) },
        "my-shared-failed" to { MySharedContent(MySharedUIState.Failed(SharingError.Unreachable)) },
        "33-stop-sharing" to {
            MySharedContent(MySharedPreviewData.loaded.copy(confirming = MySharedPreviewData.waiting))
        },
        "stop-failed" to {
            MySharedContent(
                MySharedPreviewData.loaded.copy(confirming = MySharedPreviewData.waiting, stopError = SharingError.Rejected),
            )
        },
        "stopping" to {
            MySharedContent(MySharedPreviewData.loaded.copy(confirming = MySharedPreviewData.waiting, isStopping = true))
        },
        "stopped" to { MySharedContent(MySharedPreviewData.empty.copy(stoppedName = MySharedPreviewData.waiting.name)) },
        "report-sending" to { Report(ReportUIState(reason = ReportReason.Other, isSending = true)) },
        "31-report" to { Report(ReportUIState(reason = ReportReason.Person)) },
        "report-failed" to { Report(ReportUIState(reason = ReportReason.Other, error = SharingError.Unreachable)) },
    )

    @Test
    fun renderWindow() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "sharing") {
            states.forEach { (name, state) ->
                listOf(false, true).forEach { dark ->
                    val theme = if (dark) "dark" else "light"
                    render(phone("phone-$name-$theme.png")) { Phone(dark) { PhoneShare(state) } }
                    render(desktop("desktop-$name-$theme.png")) { Desktop(dark) { DesktopShare(state) } }
                }
            }
            listOf("23-not-signed-in", "24-offline", "43-waits-for-review").forEach { name ->
                val state = states.getValue(name)
                render(phone("small-320-$name.png").copy(widthDp = 320, heightDp = 1200)) { Phone(false) { PhoneShare(state) } }
                render(phone("font200-$name.png").copy(heightDp = 1800, fontScale = 2f)) { Phone(false) { PhoneShare(state) } }
            }
        }
    }

    /** "My shared items", the question before a stop, and "Report" (#131). */
    @Test
    fun renderMySharedItemsAndReport() {
        ComposePreviewRenderer.renderIfEnabled(subdir = "sharing") {
            managing.forEach { (name, content) ->
                listOf(false, true).forEach { dark ->
                    val theme = if (dark) "dark" else "light"
                    render(phone("phone-$name-$theme.png")) { Phone(dark, content) }
                    render(desktop("desktop-$name-$theme.png")) { Desktop(dark, content) }
                }
                render(phone("small-320-$name.png").copy(widthDp = 320, heightDp = 1200)) { Phone(false, content) }
                render(phone("font200-$name.png").copy(heightDp = 1800, fontScale = 2f)) { Phone(false, content) }
            }
        }
    }

    /**
     * The sharing rules in every language they have, the longest as large text too, and the share form's line (#298).
     * The language is the one of the machine while a render runs: the resources take it from there.
     */
    @Test
    fun renderSharingRules() {
        val before = Locale.getDefault()
        try {
            listOf("en", "de", "es").forEach { language ->
                Locale.setDefault(Locale.forLanguageTag(language))
                ComposePreviewRenderer.renderIfEnabled(subdir = "sharing") {
                    listOf(false, true).forEach { dark ->
                        val name = "rules-$language-${if (dark) "dark" else "light"}"
                        render(phone("phone-10-$name.png")) { Phone(dark) { Rules(AdaptiveLayout.Phone, isReading = false) } }
                        render(phone("phone-changed-$name.png")) {
                            Phone(dark) { Rules(AdaptiveLayout.Phone, isReading = false, hasChanged = true) }
                        }
                        render(phone("phone-read-$name.png")) { Phone(dark) { Rules(AdaptiveLayout.Phone, isReading = true) } }
                        render(desktop("desktop-10-$name.png")) {
                            Desktop(dark) { Rules(AdaptiveLayout.Desktop, isReading = false) }
                        }
                        render(desktop("desktop-read-$name.png")) {
                            Desktop(dark) { Rules(AdaptiveLayout.Desktop, isReading = true) }
                        }
                    }
                    render(phone("small-320-rules-$language.png").copy(widthDp = 320, heightDp = 1200)) {
                        Phone(false) { Rules(AdaptiveLayout.Phone, isReading = false, hasChanged = true) }
                    }
                    render(phone("font200-rules-$language.png").copy(heightDp = 3400, density = 1f, fontScale = 2f)) {
                        Phone(false) { Rules(AdaptiveLayout.Phone, isReading = false, hasChanged = true) }
                    }
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    /** The report in the languages with the longer link to the email (#467). */
    @Test
    fun renderTranslatedReports() {
        val before = Locale.getDefault()
        val report: @Composable () -> Unit = { Report(ReportUIState(reason = ReportReason.Person)) }
        try {
            listOf("de", "es").forEach { language ->
                Locale.setDefault(Locale.forLanguageTag(language))
                ComposePreviewRenderer.renderIfEnabled(subdir = "sharing") {
                    render(phone("phone-31-report-$language-light.png")) { Phone(false, report) }
                    render(phone("phone-31-report-$language-dark.png")) { Phone(true, report) }
                    render(phone("small-320-31-report-$language.png").copy(widthDp = 320, heightDp = 1200)) { Phone(false, report) }
                    render(phone("font200-31-report-$language.png").copy(heightDp = 1800, fontScale = 2f)) { Phone(false, report) }
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    /** The menu, the report of a person and the question before a block (#298). */
    @Test
    fun renderModeration() {
        val target = ModerationPreviewData.rubric
        val unnamed = ModerationPreviewData.unnamedScale
        val chosen = ReportUIState(reason = ReportReason.Person)
        val windows: Map<String, @Composable (AdaptiveLayout) -> Unit> = mapOf(
            "04-report-person" to { PersonReportContent(chosen, target, it) },
            "report-person-unnamed" to { PersonReportContent(ReportUIState(), unnamed, it) },
            "report-person-failed" to { PersonReportContent(chosen.copy(error = SharingError.Unreachable), target, it) },
            "05-block-person" to { BlockQuestionContent(SharedType.Rubrics, it) },
            "rules-not-saved" to { SharingRulesContent(it, onDismiss = {}, onAccept = {}, hasFailed = true) },
        )
        ComposePreviewRenderer.renderIfEnabled(subdir = "moderation") {
            listOf(false, true).forEach { dark ->
                val theme = if (dark) "dark" else "light"
                windows.forEach { (name, content) ->
                    render(PreviewRenderConfig("phone-$name-$theme.png", 360, 780, 2f)) { Phone(dark) { content(AdaptiveLayout.Phone) } }
                    render(PreviewRenderConfig("desktop-$name-$theme.png", 1280, 800, 1f)) {
                        Desktop(dark) { content(AdaptiveLayout.Desktop) }
                    }
                }
                listOf("03-menu" to target, "menu-unnamed-scale" to unnamed).forEach { (name, shown) ->
                    render(PreviewRenderConfig("$name-$theme.png", 280, 300, 2f)) { Menu(dark, shown) }
                }
            }
            windows.filterKeys { "report" in it }.forEach { (name, content) ->
                render(PreviewRenderConfig("small-320-$name.png", 320, 900, 2f)) { Phone(false) { content(AdaptiveLayout.Phone) } }
            }
            windows.forEach { (name, content) ->
                render(PreviewRenderConfig("font130-$name.png", 360, 780, 2f, fontScale = 1.3f)) {
                    Phone(false) { content(AdaptiveLayout.Phone) }
                }
            }
            render(PreviewRenderConfig("font130-03-menu.png", 280, 360, 2f, fontScale = 1.3f)) { Menu(false, target) }
        }
    }

    @Composable
    private fun Menu(dark: Boolean, target: ModerationTarget) = AppTheme(darkTheme = dark) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) { Column { ModerationMenuItems(target) } }
    }

    @Composable
    private fun Rules(layout: AdaptiveLayout, isReading: Boolean, hasChanged: Boolean = false) = SharingRulesContent(
        layout = layout,
        onDismiss = {},
        onAccept = if (isReading) null else ({}),
        hasChanged = hasChanged,
    )

    @Composable
    private fun PhoneShare(state: ShareUIState) = ShareContent(uiState = state, layout = AdaptiveLayout.Phone, onSignIn = {})

    @Composable
    private fun DesktopShare(state: ShareUIState) = ShareContent(uiState = state, layout = AdaptiveLayout.Desktop)

    @Composable
    private fun Report(state: ReportUIState) = ReportContent(state, MySharedPreviewData.waiting.id, SharedType.Rubrics)

    private fun phone(filename: String) = PreviewRenderConfig(filename, widthDp = 390, heightDp = 960, density = 1.5f)

    private fun desktop(filename: String) = PreviewRenderConfig(filename, widthDp = 1000, heightDp = 900, density = 1f)

    /** The sheet by hand: windows do not render headlessly. */
    @Composable
    private fun Phone(dark: Boolean, content: @Composable () -> Unit) = AppTheme(darkTheme = dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(top = 24.dp),
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    content()
                }
            }
        }
    }

    @Composable
    private fun Desktop(dark: Boolean, content: @Composable () -> Unit) = AppTheme(darkTheme = dark) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.padding(24.dp).widthIn(max = 560.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    content()
                }
            }
        }
    }
}
