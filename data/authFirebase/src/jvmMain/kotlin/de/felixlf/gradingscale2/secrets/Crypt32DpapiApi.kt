package de.felixlf.gradingscale2.secrets

import com.sun.jna.platform.win32.Crypt32Util
import com.sun.jna.platform.win32.Win32Exception
import com.sun.jna.platform.win32.WinCrypt

/** Data Protection API of the current Windows user. */
internal object Crypt32DpapiApi : DpapiApi {
    override fun protect(data: ByteArray): ByteArray = Crypt32Util.cryptProtectData(data, WinCrypt.CRYPTPROTECT_UI_FORBIDDEN)

    override fun unprotect(blob: ByteArray): ByteArray? = try {
        Crypt32Util.cryptUnprotectData(blob, WinCrypt.CRYPTPROTECT_UI_FORBIDDEN)
    } catch (_: Win32Exception) {
        null
    }
}
