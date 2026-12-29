package de.felixlf.gradingscale2.export

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.activity.result.contract.ActivityResultContract

/** The one of the library sends a single MIME type; see [pickerMimeTypes] for why that is not enough. */
internal class CreateDocumentContract : ActivityResultContract<PickRequest, Uri?>() {
    override fun createIntent(context: Context, input: PickRequest): Intent {
        val types = pickerMimeTypes(input.name, input.mimeType, MimeTypeMap.getSingleton()::getMimeTypeFromExtension)
        return Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(types.first())
            .putExtra(Intent.EXTRA_MIME_TYPES, types.toTypedArray())
            .putExtra(Intent.EXTRA_TITLE, input.name)
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? = intent?.data.takeIf { resultCode == Activity.RESULT_OK }
}
