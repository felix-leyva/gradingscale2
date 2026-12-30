package de.felixlf.gradingscale2.secrets

import de.felixlf.gradingscale2.BuildConfigs.DATA_NAME
import de.felixlf.gradingscale2.BuildConfigs.ORGANIZATION
import net.harawata.appdirs.AppDirsFactory
import java.nio.file.Path

internal fun desktopDataDir(): Path = Path.of(AppDirsFactory.getInstance().getUserDataDir(DATA_NAME, null, ORGANIZATION))

/** Next to the database and preferences. Nothing is touched before the first read or write. */
internal fun desktopSecretStore(
    dataDir: Path = desktopDataDir(),
    osName: String = System.getProperty("os.name"),
): SecretStore = EncryptedFileSecretStore(
    sessionFile = dataDir.resolve("session.bin"),
    protectors = keyProtectors(dataDir, osName).map { TimedKeyProtector(it) },
)

/** The teacher's account. Its own file and OS key, so the two stores never race on one key or DPAPI blob. */
internal fun desktopAccountSecretStore(
    dataDir: Path = desktopDataDir(),
    osName: String = System.getProperty("os.name"),
): SecretStore = EncryptedFileSecretStore(
    sessionFile = dataDir.resolve("account.bin"),
    protectors = accountKeyProtectors(dataDir, osName).map { TimedKeyProtector(it) },
)

/** In order of preference: the OS store, then the owner-only file which works everywhere. */
internal fun keyProtectors(dataDir: Path, osName: String): List<KeyProtector> = listOfNotNull(
    osKeyProtector(dataDir, osName, keyName = "session"),
    OwnerOnlyFileKeyProtector(dataDir.resolve("session.key")),
)

/** Only the OS store: a copied data folder must not give access to an account. */
internal fun accountKeyProtectors(dataDir: Path, osName: String): List<KeyProtector> =
    listOfNotNull(osKeyProtector(dataDir, osName, keyName = "account"))

private fun osKeyProtector(dataDir: Path, osName: String, keyName: String): KeyProtector? = when {
    osName.startsWith("Windows") -> DpapiKeyProtector(dataDir.resolve("$keyName.dpapi"), Crypt32DpapiApi)
    osName.startsWith("Mac") -> MacosKeychainKeyProtector(ProcessCommandRunner(), DATA_NAME, "$keyName-key")
    osName.startsWith("Linux") -> SecretServiceKeyProtector(LibSecretApi(DATA_NAME, "$keyName-key"))
    else -> null
}
