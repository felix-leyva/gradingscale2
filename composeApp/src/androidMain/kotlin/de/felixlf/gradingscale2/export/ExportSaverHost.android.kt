package de.felixlf.gradingscale2.export

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import org.koin.compose.koinInject

/** The saver lives longer than an Activity, so it only asks; the Activity which is there opens the dialog. */
@Composable
internal actual fun ExportSaverHost() {
    val picker = koinInject<DocumentPicker>()
    val launcher = rememberLauncherForActivityResult(CreateDocumentContract(), picker::onAnswer)
    LaunchedEffect(picker, launcher) {
        picker.requests.collect { request ->
            if (!request.isWaiting()) return@collect
            try {
                launcher.launch(request)
            } catch (_: ActivityNotFoundException) {
                picker.onNoDialog()
            }
        }
    }
}
