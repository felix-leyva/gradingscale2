package de.felixlf.gradingscale2.secrets

import arrow.core.Either
import arrow.core.getOrElse
import arrow.core.left
import arrow.core.right
import io.github.aakira.napier.Napier
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path

/**
 * All values in one encrypted file; its plaintext is a JSON map from name to value.
 *
 * The file is opened once per process and that decision sticks: if it (or its key) could not be read,
 * values stay in memory and the file is left alone, so a locked keychain never costs a stored session.
 * Synchronized because the Firebase SDK calls from several OkHttp threads.
 *
 * [protectors] are in order of preference.
 */
internal class EncryptedFileSecretStore(
    private val sessionFile: Path,
    private val protectors: List<KeyProtector>,
) : SecretStore {
    private val values = mutableMapOf<String, String>()
    private var access: Access? = null

    @Synchronized
    override fun read(name: String): Either<SecretStoreError, String?> {
        val isMemoryOnly = opened() == Access.MemoryOnly
        val value = values[name]
        return if (value == null && isMemoryOnly) SecretStoreError.ProtectionUnavailable.left() else value.right()
    }

    @Synchronized
    override fun write(name: String, value: String): Either<SecretStoreError, Unit> {
        val current = opened()
        values[name] = value
        return persist(current)
    }

    @Synchronized
    override fun remove(name: String): Either<SecretStoreError, Unit> {
        val current = opened()
        val wasStored = values.remove(name) != null
        return if (wasStored || current == Access.MemoryOnly) persist(current) else Unit.right()
    }

    @Synchronized
    override fun erase(): Either<SecretStoreError, Unit> = Either.catch {
        Files.deleteIfExists(sessionFile)
        values.clear()
        access = null
    }.mapLeft(SecretStoreError::WriteFailed)

    override fun hasFile(): Boolean = !Files.notExists(sessionFile)

    private fun opened(): Access = access ?: open().also { access = it }

    private fun open(): Access = Either.catch { openSessionFile() }.getOrElse { memoryOnly(it::class.simpleName) }

    private fun openSessionFile(): Access {
        val file = OwnerOnlyFiles.readOrNull(sessionFile) ?: return Access.NewFile
        val protection = SessionFileCodec.protectionOf(file) ?: return Access.NewFile
        val protector = protectors.firstOrNull { it.protection == protection }
            ?: return memoryOnly("$protection is not available on this system")
        return when (val lookup = protector.load()) {
            KeyLookup.Unavailable -> memoryOnly("$protection is unavailable")
            KeyLookup.Missing -> Access.NewFile
            is KeyLookup.Found -> restore(file, Access.Keyed(protection, lookup.key))
        }
    }

    private fun restore(file: ByteArray, keyed: Access.Keyed): Access {
        val stored = SessionFileCodec.decrypt(file, keyed.key)?.let(::parse) ?: return Access.NewFile
        values.putAll(stored)
        return keyed
    }

    private fun parse(plain: ByteArray): Map<String, String>? =
        Either.catch { Json.decodeFromString(valuesSerializer, plain.decodeToString()) }.getOrNull()

    private fun persist(current: Access): Either<SecretStoreError, Unit> = when (current) {
        Access.MemoryOnly -> SecretStoreError.ProtectionUnavailable.left()
        is Access.Keyed -> save(current)
        Access.NewFile -> {
            val chosen = chooseKey()
            access = chosen ?: memoryOnly("no key could be stored")
            chosen?.let(::save) ?: SecretStoreError.ProtectionUnavailable.left()
        }
    }

    private fun chooseKey(): Access.Keyed? = protectors.firstNotNullOfOrNull { protector ->
        keyFrom(protector)?.let { Access.Keyed(protector.protection, it) }
    }

    private fun keyFrom(protector: KeyProtector): ByteArray? = when (val lookup = protector.load()) {
        is KeyLookup.Found -> lookup.key
        KeyLookup.Missing -> newSessionKey().takeIf(protector::save)
        KeyLookup.Unavailable -> null
    }

    private fun save(keyed: Access.Keyed): Either<SecretStoreError, Unit> = Either.catch {
        val plain = Json.encodeToString(valuesSerializer, values).encodeToByteArray()
        OwnerOnlyFiles.write(sessionFile, SessionFileCodec.encrypt(keyed.protection, keyed.key, plain))
    }.mapLeft(SecretStoreError::WriteFailed)

    private fun memoryOnly(reason: String?): Access {
        Napier.w("Session is kept in memory only: $reason")
        return Access.MemoryOnly
    }

    private sealed interface Access {
        /** Something may be on disk which could not be opened, so it must not be replaced. */
        data object MemoryOnly : Access

        /** Nothing usable on disk: the key is chosen at the first write. */
        data object NewFile : Access

        class Keyed(val protection: KeyProtection, val key: ByteArray) : Access
    }

    private companion object {
        val valuesSerializer = MapSerializer(String.serializer(), String.serializer())
    }
}
