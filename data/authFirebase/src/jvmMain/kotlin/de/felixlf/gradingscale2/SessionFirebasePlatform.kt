package de.felixlf.gradingscale2

import arrow.core.Either
import arrow.core.getOrElse
import com.google.firebase.FirebasePlatform
import de.felixlf.gradingscale2.secrets.SecretStore
import de.felixlf.gradingscale2.secrets.SecretStoreError
import io.github.aakira.napier.Napier
import java.util.concurrent.ConcurrentHashMap

/**
 * Keeps the signed-in user in [secrets]; the SDK's other entries (heartbeats) stay in memory.
 *
 * Never throws: the SDK writes from OkHttp callback threads, where a throw would leave the auth task unfinished.
 */
internal class SessionFirebasePlatform(private val secrets: SecretStore) : FirebasePlatform() {
    private val memory = ConcurrentHashMap<String, String>()

    override fun store(
        key: String,
        value: String,
    ) {
        if (isSession(key)) guarded { secrets.write(key, value) } else memory[key] = value
    }

    override fun retrieve(key: String): String? = if (isSession(key)) guarded { secrets.read(key) } else memory[key]

    override fun clear(key: String) {
        if (isSession(key)) guarded { secrets.remove(key) } else memory.remove(key)
    }

    override fun log(msg: String) {
        Napier.d(msg)
    }

    /** Named apps get an `[appName]` suffix. */
    private fun isSession(key: String): Boolean = key.startsWith("com.google.firebase.auth.FIREBASE_USER")

    private fun <T> guarded(operation: () -> Either<SecretStoreError, T>): T? = Either.catch(operation).fold(
        ifLeft = ::report,
        ifRight = { result -> result.getOrElse(::report) },
    )

    /** Only the type: messages could quote what was being stored. */
    private fun report(error: Any): Nothing? {
        Napier.w("Session storage failed: ${error::class.simpleName}")
        return null
    }
}
