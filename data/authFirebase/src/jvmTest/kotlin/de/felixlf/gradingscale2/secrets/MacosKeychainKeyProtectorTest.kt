package de.felixlf.gradingscale2.secrets

import kotlin.io.path.createTempDirectory
import kotlin.io.path.readBytes
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MacosKeychainKeyProtectorTest {
    private val folder = createTempDirectory("keychain")
    private val key = ByteArray(SESSION_KEY_BYTES) { it.toByte() }
    private val hex = "000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f"

    @AfterTest
    fun tearDown() {
        folder.toFile().deleteRecursively()
    }

    private fun createSUT(runner: CommandRunner) = MacosKeychainKeyProtector(runner, service = "test.service", account = "session-key")

    private fun answering(exitCode: Int, stdout: String = "") = createSUT { _, _ -> CommandResult(exitCode, stdout) }

    @Test
    fun loadReadsTheHexKeyOfTheItem() {
        val tool = FakeSecurityTool(item = hex)

        assertContentEquals(key, assertIs<KeyLookup.Found>(createSUT(tool).load()).key)
        val expected = listOf("/usr/bin/security", "find-generic-password", "-s", "test.service", "-a", "session-key", "-w")
        assertEquals(listOf(expected), tool.commands)
    }

    @Test
    fun onlyItemNotFoundIsMissing() {
        assertEquals(KeyLookup.Missing, answering(exitCode = 44).load())
        assertEquals(KeyLookup.Unavailable, answering(exitCode = 36).load())
        assertEquals(KeyLookup.Unavailable, answering(exitCode = 128).load())
        assertEquals(KeyLookup.Unavailable, createSUT { _, _ -> null }.load())
        assertEquals(KeyLookup.Unavailable, answering(exitCode = 0, stdout = "not hex").load())
        assertEquals(KeyLookup.Unavailable, answering(exitCode = 0, stdout = "0001").load())
    }

    @Test
    fun saveSendsTheKeyOnStandardInputOnly() {
        val tool = FakeSecurityTool()

        assertTrue(createSUT(tool).save(key))

        assertEquals(listOf("add-generic-password -U -s test.service -a session-key -w $hex\n"), tool.inputs)
        assertEquals(listOf("/usr/bin/security", "-i"), tool.commands.first())
        assertTrue(tool.commands.flatten().none { hex in it })
    }

    @Test
    fun saveFailsWhenTheKeyDoesNotReadBack() {
        assertFalse(answering(exitCode = 0, stdout = "ff".repeat(SESSION_KEY_BYTES)).save(key))
        assertFalse(answering(exitCode = 44).save(key))
        assertFalse(createSUT { _, _ -> null }.save(key))
    }

    @Test
    fun newSessionFileReusesTheKeychainKey() {
        val tool = FakeSecurityTool(item = hex)

        EncryptedFileSecretStore(folder.resolve("session.bin"), listOf(createSUT(tool))).write("user", "user-secret")

        assertTrue(tool.inputs.isEmpty())
        assertEquals(hex, tool.item)
    }

    @Test
    fun newSessionFileAddsAKeyWhenTheKeychainHasNone() {
        val tool = FakeSecurityTool()
        val sessionFile = folder.resolve("session.bin")

        EncryptedFileSecretStore(sessionFile, listOf(createSUT(tool))).write("user", "user-secret")

        assertEquals(1, tool.inputs.size)
        assertEquals(KeyProtection.MacosKeychain.id, sessionFile.readBytes()[4])
    }
}
