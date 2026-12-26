package de.felixlf.gradingscale2.secrets

internal interface DpapiApi {
    fun protect(data: ByteArray): ByteArray

    /** Null when Windows rejects the blob: another user, another machine or altered bytes. */
    fun unprotect(blob: ByteArray): ByteArray?
}
