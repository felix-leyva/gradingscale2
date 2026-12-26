package de.felixlf.gradingscale2.secrets

import de.felixlf.gradingscale2.BuildConfigs.ORGANIZATION
import de.felixlf.gradingscale2.BuildConfigs.PACKAGE_NAME
import net.harawata.appdirs.AppDirsFactory
import java.nio.file.Path

/** Next to the database and preferences. Nothing is touched before the first read or write. */
internal fun desktopSecretStore(
    dataDir: Path = Path.of(AppDirsFactory.getInstance().getUserDataDir(PACKAGE_NAME, null, ORGANIZATION)),
    osName: String = System.getProperty("os.name"),
): SecretStore = EncryptedFileSecretStore(
    sessionFile = dataDir.resolve("session.bin"),
    protectors = keyProtectors(dataDir, osName).map { TimedKeyProtector(it) },
)

/** In order of preference: the OS store, then the owner-only file which works everywhere. */
internal fun keyProtectors(dataDir: Path, osName: String): List<KeyProtector> = listOfNotNull(
    osKeyProtector(dataDir, osName),
    OwnerOnlyFileKeyProtector(dataDir.resolve("session.key")),
)

private fun osKeyProtector(dataDir: Path, osName: String): KeyProtector? = when {
    osName.startsWith("Windows") -> DpapiKeyProtector(dataDir.resolve("session.dpapi"), Crypt32DpapiApi)
    osName.startsWith("Mac") -> MacosKeychainKeyProtector(ProcessCommandRunner(), PACKAGE_NAME)
    osName.startsWith("Linux") -> SecretServiceKeyProtector(LibSecretApi(PACKAGE_NAME))
    else -> null
}
