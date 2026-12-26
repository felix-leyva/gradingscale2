package de.felixlf.gradingscale2.secrets

/**
 * Login keychain through Apple's `security` tool: the item then trusts a stable Apple binary rather than
 * our JVM, which changes with every update.
 */
internal class MacosKeychainKeyProtector(
    private val runner: CommandRunner,
    private val service: String,
) : KeyProtector {
    override val protection = KeyProtection.MacosKeychain

    override fun load(): KeyLookup {
        val result = runner.run(listOf(SECURITY, "find-generic-password", "-s", service, "-a", ACCOUNT, "-w"), stdin = null)
        return when (result?.exitCode) {
            0 -> result.stdout.sessionKeyFromHex()?.let(KeyLookup::Found) ?: KeyLookup.Unavailable
            ITEM_NOT_FOUND -> KeyLookup.Missing
            else -> KeyLookup.Unavailable
        }
    }

    /** The command goes through stdin so the key never shows up in the process list. */
    override fun save(key: ByteArray): Boolean {
        val command = "add-generic-password -U -s $service -a $ACCOUNT -w ${key.toHexString()}\n"
        runner.run(listOf(SECURITY, "-i"), stdin = command) ?: return false
        // Interactive mode can exit with 0 although the command failed.
        return load().holds(key)
    }

    private companion object {
        const val SECURITY = "/usr/bin/security"
        const val ACCOUNT = "session-key"
        const val ITEM_NOT_FOUND = 44
    }
}
