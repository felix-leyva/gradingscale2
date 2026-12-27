package de.felixlf.gradingscale2.export

import de.felixlf.gradingscale2.entities.features.export.ExportSaveStop
import de.felixlf.gradingscale2.entities.util.DispatcherProvider
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.Foundation.NSURL
import platform.UIKit.UIActivityTypeAssignToContact
import platform.UIKit.UIActivityTypeCopyToPasteboard
import platform.UIKit.UIActivityTypePrint
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.popoverPresentationController
import kotlin.coroutines.resume

/** The share sheet of iOS, without the ways that keep no file. */
@OptIn(ExperimentalForeignApi::class)
internal class ShareSheet(
    private val dispatcherProvider: DispatcherProvider,
) {
    /** Null = the teacher chose a way and it took the files. */
    suspend fun share(files: List<NSURL>): ExportSaveStop? = withContext(dispatcherProvider.main) {
        val presenter = topViewController() ?: return@withContext ExportSaveStop.Failed
        suspendCancellableCoroutine<ExportSaveStop?> { continuation ->
            presenter.presentViewController(sheetFor(files, presenter, continuation), animated = true, completion = null)
        }
    }

    private fun sheetFor(
        files: List<NSURL>,
        presenter: UIViewController,
        continuation: CancellableContinuation<ExportSaveStop?>,
    ): UIActivityViewController {
        val sheet = UIActivityViewController(activityItems = files, applicationActivities = null)
        sheet.excludedActivityTypes = listOf(UIActivityTypeCopyToPasteboard, UIActivityTypePrint, UIActivityTypeAssignToContact)
        // An iPad shows it as a popover and ends the app without a place to point at.
        sheet.popoverPresentationController?.run {
            sourceView = presenter.view
            sourceRect = presenter.view.bounds
        }
        sheet.completionWithItemsHandler = { activity, isCompleted, _, error ->
            // A way that was cancelled leads back to the sheet, which is still open and calls again.
            val isSheetStillOpen = !isCompleted && error == null && activity != null && sheet.presentingViewController != null
            if (!isSheetStillOpen) {
                if (continuation.isActive) {
                    continuation.resume(
                        when {
                            error != null -> ExportSaveStop.Failed
                            isCompleted -> null
                            else -> ExportSaveStop.Cancelled
                        },
                    )
                }
                // The handler holds the sheet which holds the handler: neither would ever be freed.
                sheet.completionWithItemsHandler = null
            }
        }
        return sheet
    }

    private fun topViewController(): UIViewController? =
        generateSequence(keyWindow()?.rootViewController) { it.presentedViewController }.lastOrNull()

    private fun keyWindow(): UIWindow? = UIApplication.sharedApplication.connectedScenes
        .filterIsInstance<UIWindowScene>()
        .flatMap { it.windows.filterIsInstance<UIWindow>() }
        .firstOrNull { it.isKeyWindow() }
}
