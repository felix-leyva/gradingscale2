package de.felixlf.gradingscale2.secrets

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import com.sun.jna.ptr.PointerByReference

/**
 * libsecret through JNA. The C functions are variadic: every call ends its attribute list with an
 * explicit null. Libraries load on first use, so a system without libsecret only fails inside a call.
 *
 * The item is found by its own attributes, not by the schema name: gnome-keyring finds nothing in a
 * locked keyring when the schema name is part of the search, which would read as "no key stored".
 */
@Suppress("ktlint:standard:function-naming")
internal class LibSecretApi(private val application: String) : SecretServiceApi {
    private val secret by lazy { Native.load("libsecret-1.so.0", Secret::class.java) }
    private val glib by lazy { Native.load("libglib-2.0.so.0", Glib::class.java) }
    private val objectUnref by lazy { NativeLibrary.getInstance("libgobject-2.0.so.0").getFunction("g_object_unref") }
    private val schema by lazy {
        checkNotNull(
            secret.secret_schema_new(
                application,
                SCHEMA_DONT_MATCH_NAME,
                APPLICATION_ATTRIBUTE,
                ATTRIBUTE_STRING,
                ACCOUNT_ATTRIBUTE,
                ATTRIBUTE_STRING,
                null,
            ),
        )
    }
    private val item: Array<Any?> by lazy { arrayOf(APPLICATION_ATTRIBUTE, application, ACCOUNT_ATTRIBUTE, ACCOUNT, null) }

    override fun store(secret: String): Boolean = call { error ->
        this.secret.secret_password_store_sync(schema, null, LABEL, secret, null, error, *item)
    }.fold(ifLeft = { false }, ifRight = { stored -> stored != 0 })

    override fun lookup(): Either<SecretServiceError, String?> =
        call { error -> secret.secret_password_lookup_sync(schema, null, error, *item) }
            .map { password -> password?.let(::readAndFree) }

    override fun search(): Either<SecretServiceError, Boolean> =
        call { error -> secret.secret_password_search_sync(schema, SEARCH_ALL, null, error, *item) }
            .map { items -> items?.also { glib.g_list_free_full(it, objectUnref) } != null }

    private fun <T> call(function: (PointerByReference) -> T): Either<SecretServiceError, T> {
        val error = PointerByReference()
        val result = function(error)
        val failure = error.value ?: return result.right()
        glib.g_error_free(failure)
        return SecretServiceError.left()
    }

    private fun readAndFree(password: Pointer): String = password.getString(0).also { secret.secret_password_free(password) }

    internal interface Secret : Library {
        fun secret_schema_new(name: String, flags: Int, vararg attributes: Any?): Pointer?

        fun secret_password_store_sync(
            schema: Pointer,
            collection: String?,
            label: String,
            password: String,
            cancellable: Pointer?,
            error: PointerByReference,
            vararg attributes: Any?,
        ): Int

        fun secret_password_lookup_sync(
            schema: Pointer,
            cancellable: Pointer?,
            error: PointerByReference,
            vararg attributes: Any?,
        ): Pointer?

        fun secret_password_search_sync(
            schema: Pointer,
            flags: Int,
            cancellable: Pointer?,
            error: PointerByReference,
            vararg attributes: Any?,
        ): Pointer?

        fun secret_password_free(password: Pointer)
    }

    internal interface Glib : Library {
        fun g_error_free(error: Pointer)

        fun g_list_free_full(list: Pointer, freeElement: Pointer)
    }

    private companion object {
        const val LABEL = "Grading Scale session key"
        const val APPLICATION_ATTRIBUTE = "application"
        const val ACCOUNT_ATTRIBUTE = "account"
        const val ACCOUNT = "session-key"
        const val SCHEMA_DONT_MATCH_NAME = 1 shl 1
        const val ATTRIBUTE_STRING = 0
        const val SEARCH_ALL = 1 shl 1
    }
}
