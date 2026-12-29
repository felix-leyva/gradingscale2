package de.felixlf.gradingscale2.entities.features.account.syncchanges

import de.felixlf.gradingscale2.entities.sync.SyncCollectionType

/**
 * The mail that "Send report" drafts, as a `mailto:` address, which the teacher sees before it leaves. It takes no notice on
 * purpose: what it says can hold no name and no row key. English, because it is for the developer.
 */
internal object SyncReportMail {
    private const val SUBJECT = "Grading Scale: a change was not uploaded"
    private const val UNRESERVED = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_.~"

    fun uri(address: String, collection: SyncCollectionType, code: String, appVersion: String): String {
        val body = "Kind of data: ${collection.wireName}\r\nError: $code\r\nApp version: $appVersion"
        return "mailto:$address?subject=${encode(SUBJECT)}&body=${encode(body)}"
    }

    private fun encode(text: String): String = text.encodeToByteArray().joinToString("") { byte ->
        val char = byte.toInt().toChar()
        if (char in UNRESERVED) char.toString() else "%" + byte.toUByte().toString(HEX).uppercase().padStart(2, '0')
    }

    private const val HEX = 16
}
