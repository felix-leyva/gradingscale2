package de.felixlf.gradingscale2.secrets

import arrow.core.left
import arrow.core.right
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.createDirectory
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteExisting
import kotlin.io.path.exists
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class EncryptedFileSecretStoreTest {
    private val folder = createTempDirectory("secret-store")
    private val sessionFile = folder.resolve("session.bin")
    private val keyFile = folder.resolve("session.key")
    private val unavailable = SecretStoreError.ProtectionUnavailable.left()

    @AfterTest
    fun tearDown() {
        folder.toFile().deleteRecursively()
    }

    private fun fileStore() = createStore(OwnerOnlyFileKeyProtector(keyFile))

    private fun createStore(vararg protectors: KeyProtector) = EncryptedFileSecretStore(sessionFile, protectors.toList())

    @Test
    fun nothingStoredReadsAsNullWithoutTouchingTheDisk() {
        val protector = FakeKeyProtector()

        assertEquals(null.right(), createStore(protector).read("user"))
        assertEquals(Unit.right(), createStore(protector).remove("user"))
        assertEquals(0, protector.loads)
        assertTrue(folder.listDirectoryEntries().isEmpty())
    }

    @Test
    fun valuesSurviveANewInstanceAndCanBeRemoved() {
        val first = fileStore()
        first.write("user", "user-secret")
        first.write("other", "other-secret")

        assertEquals("user-secret".right(), fileStore().read("user"))
        assertEquals("other-secret".right(), fileStore().read("other"))

        assertEquals(Unit.right(), fileStore().remove("user"))

        assertEquals(null.right(), fileStore().read("user"))
        assertEquals("other-secret".right(), fileStore().read("other"))
    }

    @Test
    fun fileIsEncryptedWithAFreshIvAndNoTemporaryFilesStay() {
        val store = fileStore()
        store.write("user-name", "user-secret")
        val first = sessionFile.readBytes()
        store.write("user-name", "user-secret")

        assertFalse(first.contentEquals(sessionFile.readBytes()))
        val text = first.decodeToString()
        assertFalse("user-secret" in text)
        assertFalse("user-name" in text)
        assertContentEquals("GSS1".encodeToByteArray() + KeyProtection.OwnerOnlyFile.id, first.copyOf(5))
        assertEquals(setOf("session.bin", "session.key"), folder.listDirectoryEntries().map { it.name }.toSet())
    }

    @Test
    fun filesAreReadableByTheOwnerOnly() {
        if ("posix" !in FileSystems.getDefault().supportedFileAttributeViews()) return

        fileStore().write("user", "user-secret")

        val ownerOnly = PosixFilePermissions.fromString("rw-------")
        assertEquals(ownerOnly, Files.getPosixFilePermissions(sessionFile))
        assertEquals(ownerOnly, Files.getPosixFilePermissions(keyFile))
    }

    @Test
    fun damagedFileStartsANewSession() {
        fileStore().write("user", "user-secret")
        val valid = sessionFile.readBytes()
        val damaged = mapOf(
            "empty" to ByteArray(0),
            "header only" to valid.copyOf(5),
            "truncated" to valid.copyOf(valid.size - 1),
            "random" to ByteArray(64) { it.toByte() },
            "other magic" to valid.flipped(0),
            "unknown protection" to valid.flipped(4),
            "other iv" to valid.flipped(5),
            "other tag" to valid.flipped(valid.lastIndex),
        )

        damaged.forEach { (damage, bytes) ->
            sessionFile.writeBytes(bytes)
            val store = fileStore()
            assertEquals(null.right(), store.read("user"), damage)
            assertContentEquals(bytes, sessionFile.readBytes(), damage)

            assertEquals(Unit.right(), store.write("user", damage))
            assertEquals(damage.right(), fileStore().read("user"), damage)
        }
    }

    @Test
    fun authenticContentWhichIsNotAJsonMapStartsANewSession() {
        val key = newSessionKey()
        keyFile.writeBytes(key)
        sessionFile.writeBytes(SessionFileCodec.encrypt(KeyProtection.OwnerOnlyFile, key, "[1]".encodeToByteArray()))

        assertEquals(null.right(), fileStore().read("user"))
    }

    @Test
    fun unavailableKeyNeverReplacesTheSessionFile() {
        createStore(FakeKeyProtector()).write("user", "kept-secret")
        val before = sessionFile.readBytes()
        val store = createStore(FakeKeyProtector(scripted = arrayOf(KeyLookup.Unavailable)))

        assertEquals(unavailable, store.read("user"))
        assertEquals(unavailable, store.write("user", "memory-secret"))
        assertEquals("memory-secret".right(), store.read("user"))
        assertEquals(unavailable, store.remove("user"))
        assertEquals(unavailable, store.read("user"))
        assertContentEquals(before, sessionFile.readBytes())
    }

    @Test
    fun unavailableStaysTheDecisionEvenWhenTheKeyWouldAnswerLater() {
        val working = FakeKeyProtector()
        createStore(working).write("user", "kept-secret")
        val before = sessionFile.readBytes()
        val unlocksLater = FakeKeyProtector(key = working.key, scripted = arrayOf(KeyLookup.Unavailable))
        val store = createStore(unlocksLater)

        store.read("user")
        store.write("user", "memory-secret")
        store.remove("user")

        assertEquals(1, unlocksLater.loads)
        assertEquals(0, unlocksLater.saves)
        assertContentEquals(before, sessionFile.readBytes())
    }

    @Test
    fun missingKeyStartsANewSessionWhichReplacesTheFile() {
        createStore(FakeKeyProtector()).write("user", "lost-secret")
        val emptyKeychain = FakeKeyProtector()
        val store = createStore(emptyKeychain)

        assertEquals(null.right(), store.read("user"))
        assertEquals(Unit.right(), store.write("user", "new-secret"))
        assertEquals("new-secret".right(), createStore(emptyKeychain).read("user"))
    }

    @Test
    fun existingFileAsksOnlyTheProtectorInItsHeader() {
        fileStore().write("user", "user-secret")
        val osProtector = FakeKeyProtector()
        val store = createStore(osProtector, OwnerOnlyFileKeyProtector(keyFile))

        assertEquals("user-secret".right(), store.read("user"))
        store.write("user", "next-secret")

        assertEquals(0, osProtector.loads)
        assertEquals(0, osProtector.saves)
        assertEquals("next-secret".right(), fileStore().read("user"))
    }

    @Test
    fun protectorOfTheHeaderMissingOnThisSystemKeepsTheFile() {
        createStore(FakeKeyProtector(KeyProtection.WindowsDpapi)).write("user", "user-secret")
        val before = sessionFile.readBytes()
        val store = fileStore()

        assertEquals(unavailable, store.read("user"))
        assertEquals(unavailable, store.write("user", "memory-secret"))
        assertContentEquals(before, sessionFile.readBytes())
    }

    @Test
    fun unreadableSessionFileIsLeftAlone() {
        sessionFile.createDirectory()
        val store = fileStore()

        assertEquals(unavailable, store.read("user"))
        assertEquals(unavailable, store.write("user", "memory-secret"))
        assertTrue(sessionFile.isDirectory())
        assertFalse(keyFile.exists())
    }

    @Test
    fun unreadableKeyFileKeepsTheSessionFile() {
        fileStore().write("user", "user-secret")
        val before = sessionFile.readBytes()
        keyFile.deleteExisting()
        keyFile.createDirectory()
        val store = fileStore()

        assertEquals(unavailable, store.read("user"))
        assertEquals(unavailable, store.write("user", "memory-secret"))
        assertContentEquals(before, sessionFile.readBytes())
        assertTrue(keyFile.isDirectory())
    }

    @Test
    fun newFileReusesAnExistingKey() {
        val existing = newSessionKey()
        val protector = FakeKeyProtector(key = existing)

        createStore(protector).write("user", "user-secret")

        assertEquals(0, protector.saves)
        assertContentEquals(existing, protector.key)
    }

    @Test
    fun newFileUsesTheNextProtectorWhenSavingFails() {
        val refusing = FakeKeyProtector(acceptsSave = false)

        createStore(refusing, OwnerOnlyFileKeyProtector(keyFile)).write("user", "user-secret")

        assertEquals(1, refusing.saves)
        assertHeader(KeyProtection.OwnerOnlyFile, sessionFile)
        assertEquals("user-secret".right(), fileStore().read("user"))
    }

    @Test
    fun newFileDoesNotWriteIntoAnUnavailableProtector() {
        val locked = FakeKeyProtector(scripted = arrayOf(KeyLookup.Unavailable))

        createStore(locked, OwnerOnlyFileKeyProtector(keyFile)).write("user", "user-secret")

        assertEquals(0, locked.saves)
        assertHeader(KeyProtection.OwnerOnlyFile, sessionFile)
    }

    @Test
    fun noUsableProtectorKeepsValuesInMemoryOnly() {
        val first = FakeKeyProtector(acceptsSave = false)
        val second = FakeKeyProtector(KeyProtection.OwnerOnlyFile, acceptsSave = false)
        val store = createStore(first, second)

        assertEquals(unavailable, store.write("user", "memory-secret"))
        assertEquals(unavailable, store.write("user", "memory-secret"))
        assertEquals("memory-secret".right(), store.read("user"))
        assertEquals(1, first.saves)
        assertFalse(sessionFile.exists())
    }

    @Test
    fun failedWriteIsReportedAndTheValueStaysReadable() {
        val store = fileStore()
        store.write("user", "user-secret")
        sessionFile.deleteExisting()
        sessionFile.createDirectory().resolve("blocker").writeBytes(ByteArray(1))

        val result = store.write("user", "next-secret")

        assertIs<SecretStoreError.WriteFailed>(result.leftOrNull())
        assertEquals("next-secret".right(), store.read("user"))
        assertEquals(setOf("session.bin", "session.key"), folder.listDirectoryEntries().map { it.name }.toSet())
    }

    @Test
    fun eraseDeletesTheFileEvenWhenLockedAndTheNextWriteDecidesAnew() {
        val keychain = FakeKeyProtector()
        createStore(keychain).write("user", "user-secret")
        val store = createStore(FakeKeyProtector(key = keychain.key, scripted = arrayOf(KeyLookup.Unavailable)))
        assertEquals(unavailable, store.read("user"))
        assertTrue(store.hasFile())

        assertEquals(Unit.right(), store.erase())

        assertFalse(store.hasFile())
        assertEquals(null.right(), store.read("user"))
        assertEquals(Unit.right(), store.write("user", "next-secret"))
        assertTrue(sessionFile.exists())
    }

    @Test
    fun eraseForgetsTheValues() {
        val store = fileStore()
        store.write("user", "user-secret")

        store.erase()

        assertEquals(null.right(), store.read("user"))
        assertTrue(keyFile.exists())
    }

    @Test
    fun failedEraseIsReported() {
        sessionFile.createDirectory().resolve("blocker").writeBytes(ByteArray(1))

        assertIs<SecretStoreError.WriteFailed>(fileStore().erase().leftOrNull())
    }

    private fun assertHeader(protection: KeyProtection, file: Path) = assertEquals(protection.id, file.readBytes()[4])

    private fun ByteArray.flipped(index: Int): ByteArray = copyOf().also { it[index] = (it[index].toInt() xor 0x40).toByte() }
}
