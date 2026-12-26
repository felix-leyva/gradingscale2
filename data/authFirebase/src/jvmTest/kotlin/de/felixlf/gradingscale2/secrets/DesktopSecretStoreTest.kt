package de.felixlf.gradingscale2.secrets

import kotlin.io.path.createTempDirectory
import kotlin.io.path.exists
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
    fun creatingTheStoreDoesNotTouchTheDisk() {
        val dataDir = folder.resolve("data")

        desktopSecretStore(dataDir, osName = "Linux")

        assertFalse(dataDir.exists())
    }
}
