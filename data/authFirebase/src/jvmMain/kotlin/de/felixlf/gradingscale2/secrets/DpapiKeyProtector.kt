package de.felixlf.gradingscale2.secrets

import arrow.core.Either
import java.nio.file.Path

/** Keeps the key in [blobFile], wrapped so that only the same Windows user can open it. */
internal class DpapiKeyProtector(
    private val blobFile: Path,
    private val dpapi: DpapiApi,
) : KeyProtector {
    override val protection = KeyProtection.WindowsDpapi

    override fun load(): KeyLookup = Either.catch { OwnerOnlyFiles.readOrNull(blobFile) }.fold(
        ifLeft = { KeyLookup.Unavailable },
        ifRight = { blob -> blob?.let(::unwrap) ?: KeyLookup.Missing },
    )

    override fun save(key: ByteArray): Boolean =
        Either.catch { OwnerOnlyFiles.write(blobFile, dpapi.protect(key)) }.isRight() && load().holds(key)

    private fun unwrap(blob: ByteArray): KeyLookup? =
        dpapi.unprotect(blob)?.takeIf { it.size == SESSION_KEY_BYTES }?.let(KeyLookup::Found)
}
