package de.felixlf.gradingscale2.secrets

internal class SecretServiceKeyProtector(private val secretService: SecretServiceApi) : KeyProtector {
    override val protection = KeyProtection.SecretService

    override fun load(): KeyLookup = secretService.lookup().fold(
        ifLeft = { KeyLookup.Unavailable },
        ifRight = { secret -> if (secret == null) absentOrLocked() else decode(secret) },
    )

    override fun save(key: ByteArray): Boolean = secretService.store(key.toHexString()) && load().holds(key)

    private fun decode(secret: String): KeyLookup = secret.sessionKeyFromHex()?.let(KeyLookup::Found) ?: KeyLookup.Unavailable

    /** A dismissed unlock dialog also gives no secret: only a search which finds nothing proves there is no key. */
    private fun absentOrLocked(): KeyLookup = secretService.search().fold(
        ifLeft = { KeyLookup.Unavailable },
        ifRight = { exists -> if (exists) KeyLookup.Unavailable else KeyLookup.Missing },
    )
}
