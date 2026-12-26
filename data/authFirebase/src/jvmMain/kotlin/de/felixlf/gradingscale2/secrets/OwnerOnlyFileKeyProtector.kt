package de.felixlf.gradingscale2.secrets

import arrow.core.Either
import java.nio.file.Path

/** Fallback without an OS keychain: the raw key in a file only the owner can read. */
internal class OwnerOnlyFileKeyProtector(private val keyFile: Path) : KeyProtector {
    override val protection = KeyProtection.OwnerOnlyFile

    override fun load(): KeyLookup = Either.catch { OwnerOnlyFiles.readOrNull(keyFile) }.fold(
        ifLeft = { KeyLookup.Unavailable },
        ifRight = { bytes -> bytes?.takeIf { it.size == SESSION_KEY_BYTES }?.let(KeyLookup::Found) ?: KeyLookup.Missing },
    )

    override fun save(key: ByteArray): Boolean =
        Either.catch { OwnerOnlyFiles.write(keyFile, key) }.isRight() && load().holds(key)
}
