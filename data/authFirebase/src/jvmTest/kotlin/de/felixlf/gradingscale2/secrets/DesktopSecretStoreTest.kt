package de.felixlf.gradingscale2.secrets

import kotlin.io.path.createTempDirectory
import kotlin.io.path.exists
import kotlin.io.path.name
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class DesktopSecretStoreTest {
    private val folder = createTempDirectory("desktop-store")

    @AfterTest
    fun tearDown() {
        folder.toFile().deleteRecursively()
    }

    private fun protections(osName: String) = keyProtectors(folder, osName).map { it.protection }

    @Test
    fun eachOsTriesItsStoreBeforeTheOwnerOnlyFile() {
        val fallback = KeyProtection.OwnerOnlyFile
        assertEquals(listOf(KeyProtection.WindowsDpapi, fallback), protections("Windows 11"))
        assertEquals(listOf(KeyProtection.MacosKeychain, fallback), protections("Mac OS X"))
        assertEquals(listOf(KeyProtection.SecretService, fallback), protections("Linux"))
        assertEquals(listOf(fallback), protections("FreeBSD"))
    }

    @Test
    fun theAccountStoreHasNoOwnerOnlyFallback() {
        fun accountProtections(osName: String) = accountKeyProtectors(folder, osName).map { it.protection }

        assertEquals(listOf(KeyProtection.WindowsDpapi), accountProtections("Windows 11"))
        assertEquals(listOf(KeyProtection.MacosKeychain), accountProtections("Mac OS X"))
        assertEquals(listOf(KeyProtection.SecretService), accountProtections("Linux"))
        assertEquals(emptyList(), accountProtections("FreeBSD"))
    }

    /** A renamed key is a lost key: whatever it protects cannot be opened any more. */
    @Test
    fun eachStoreKeepsItsKeyUnderAFixedName() {
        val systems = listOf("Windows 11", "Mac OS X", "Linux")

        assertEquals(
            listOf("session.dpapi", "session-key", "session-key"),
            systems.map { osKeyName(keyProtectors(folder, it).first()) },
        )
        assertEquals(
            listOf("account.dpapi", "account-key", "account-key"),
            systems.map { osKeyName(accountKeyProtectors(folder, it).single()) },
        )
    }

    private fun osKeyName(protector: KeyProtector): String = when (protector) {
        is DpapiKeyProtector -> protector.blobFile.name
        is MacosKeychainKeyProtector -> protector.account
        is SecretServiceKeyProtector -> (protector.secretService as LibSecretApi).account
        else -> error("Not an OS key store: ${protector.protection}")
    }

    @Test
    fun creatingTheStoreDoesNotTouchTheDisk() {
        val dataDir = folder.resolve("data")

        desktopSecretStore(dataDir, osName = "Linux")
        desktopAccountSecretStore(dataDir, osName = "Linux")

        assertFalse(dataDir.exists())
    }
}
