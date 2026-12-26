package de.felixlf.gradingscale2

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import de.felixlf.gradingscale2.secrets.SecretStore
import de.felixlf.gradingscale2.secrets.SecretStoreError
import java.util.concurrent.ConcurrentHashMap

internal class FakeSecretStore(
    private val failure: SecretStoreError? = null,
    private val crash: Throwable? = null,
    var eraseFailure: SecretStoreError? = null,
) : SecretStore {
    val values = ConcurrentHashMap<String, String>()

    override fun read(name: String): Either<SecretStoreError, String?> = answer { values[name] }

    override fun write(name: String, value: String): Either<SecretStoreError, Unit> = answer { values[name] = value }

    override fun remove(name: String): Either<SecretStoreError, Unit> = answer { values.remove(name) }.map {}

    override fun erase(): Either<SecretStoreError, Unit> = eraseFailure?.left() ?: answer { values.clear() }

    override fun hasFile(): Boolean = values.isNotEmpty()

    private fun <T> answer(operation: () -> T): Either<SecretStoreError, T> {
        crash?.let { throw it }
        return failure?.left() ?: operation().right()
    }
}
