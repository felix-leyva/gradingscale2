package de.felixlf.gradingscale2.account

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/** The Firebase Auth endpoints the desktop clients call. "Method" is the part after `accounts:`, or `token`. */
internal class FakeAuthServer {
    class User(val uid: String, val email: String, var password: String?, var isVerified: Boolean = false) {
        var googleEmail: String? = null
        var displayName: String? = null
        var photoUrl: String? = null
    }

    class Rejection(val status: Int, val message: String)

    /** Keeps a request waiting until [release] is completed. */
    class Hold {
        val arrived = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
    }

    val users = mutableListOf<User>()
    val mails = mutableListOf<String>()
    val requests = mutableListOf<HttpRequestData>()
    val methods: List<String> get() = requests.map(::methodOf)
    val rejections = ConcurrentHashMap<String, Rejection>()
    val holds = ConcurrentHashMap<String, Hold>()

    /** Rejections of single refreshes, keyed by refresh token or uid. */
    val refreshRejections = ConcurrentHashMap<String, Rejection>()
    var isOffline = false

    /** Every answer is a 200 which is not JSON, as a captive portal gives. */
    var isGarbled = false
    var isEnumerationProtected = true

    private val idTokens = ConcurrentHashMap<String, String>()
    private val refreshTokens = ConcurrentHashMap<String, String>()
    private var issued = 0

    val engine = MockEngine { request -> handle(request) }

    fun addUser(email: String, password: String = PASSWORD): User = User("uid-${users.size + 1}", email, password).also(users::add)

    /** As a sign-in elsewhere, for example on the web page, would hand out. */
    fun issueRefreshToken(user: User): String = issue(refreshTokens, "refresh", user.uid)

    fun forgetIdTokens() = idTokens.clear()

    fun uidOf(idToken: String): String? = idTokens[idToken]

    fun fieldsOf(request: HttpRequestData): Map<String, String> = when (val body = request.body) {
        is FormDataContent -> body.formData.entries().associate { it.key to it.value.single() }
        is TextContent -> Json.parseToJsonElement(body.text).jsonObject.mapValues { (_, value) ->
            if (value is JsonPrimitive) value.content else value.toString()
        }
        else -> error("Unexpected body $body")
    }

    private fun methodOf(request: HttpRequestData) = request.url.encodedPath.substringAfterLast('/').substringAfter(':')

    private suspend fun MockRequestHandleScope.handle(request: HttpRequestData): HttpResponseData {
        synchronized(requests) { requests += request }
        val method = methodOf(request)
        holds[method]?.let {
            it.arrived.complete(Unit)
            it.release.await()
        }
        if (isOffline) throw IOException("offline")
        rejections[method]?.let { return reject(it.message, it.status) }
        if (isGarbled) return ok("<html>secret-token captive portal</html>")
        val fields = fieldsOf(request)
        return when (method) {
            "signUp" -> signUp(fields["email"], fields["password"])
            "signInWithPassword" -> signIn(fields.getValue("email"), fields.getValue("password"))
            "lookup" -> withUser(fields.getValue("idToken")) { lookup(it) }
            "update" -> withUser(fields.getValue("idToken")) { update(it, fields) }
            "delete" -> withUser(fields.getValue("idToken")) { delete(it) }
            "sendOobCode" -> sendOobCode(fields)
            "token" -> refresh(fields.getValue("refresh_token"))
            else -> reject("UNKNOWN_METHOD", 404)
        }
    }

    /** Without email and password the new user is anonymous. */
    private fun MockRequestHandleScope.signUp(email: String?, password: String?): HttpResponseData = when {
        email == null -> signedIn(addUser(email = "", password = ""))
        users.any { it.email == email } -> reject("EMAIL_EXISTS")
        else -> signedIn(addUser(email, checkNotNull(password)))
    }

    private fun MockRequestHandleScope.signIn(email: String, password: String): HttpResponseData {
        val user = users.firstOrNull { it.email == email }
        return when {
            user?.password == password -> signedIn(user)
            isEnumerationProtected -> reject("INVALID_LOGIN_CREDENTIALS")
            user == null -> reject("EMAIL_NOT_FOUND")
            else -> reject("INVALID_PASSWORD")
        }
    }

    private fun MockRequestHandleScope.signedIn(user: User) = ok(
        """{"localId":"${user.uid}","idToken":"${issue(idTokens, "id", user.uid)}",""" +
            """"refreshToken":"${issue(refreshTokens, "refresh", user.uid)}","expiresIn":"3600"}""",
    )

    private fun MockRequestHandleScope.lookup(user: User): HttpResponseData {
        val profile = user.displayName?.let { ""","displayName":"$it"""" }.orEmpty() +
            user.photoUrl?.let { ""","photoUrl":"$it"""" }.orEmpty()
        return ok(
            """{"users":[{"localId":"${user.uid}","email":"${user.email}","emailVerified":${user.isVerified}$profile,""" +
                """"providerUserInfo":[${providersOf(user)}]}]}""",
        )
    }

    private fun providersOf(user: User): String = listOfNotNull(
        user.password?.takeIf { user.email.isNotEmpty() }?.let { """{"providerId":"password","email":"${user.email}"}""" },
        user.googleEmail?.let { """{"providerId":"google.com","email":"$it"}""" },
    ).joinToString(",")

    /** A new password revokes the older refresh tokens, so the answer brings new ones. */
    private fun MockRequestHandleScope.update(user: User, fields: Map<String, String>): HttpResponseData {
        val password = fields["password"]
        val removed = fields["deleteProvider"]
        return when {
            password != null -> {
                user.password = password
                refreshTokens.values.removeAll { it == user.uid }
                signedIn(user)
            }
            removed != null -> {
                if ("password" in removed) user.password = null
                if ("google.com" in removed) user.googleEmail = null
                ok("""{"localId":"${user.uid}"}""")
            }
            else -> removeAttributes(user, fields.getValue("deleteAttribute"))
        }
    }

    private fun MockRequestHandleScope.removeAttributes(user: User, attributes: String): HttpResponseData {
        if ("DISPLAY_NAME" in attributes) user.displayName = null
        if ("PHOTO_URL" in attributes) user.photoUrl = null
        return ok("""{"localId":"${user.uid}"}""")
    }

    private fun MockRequestHandleScope.delete(user: User): HttpResponseData {
        users -= user
        return ok("""{"kind":"identitytoolkit#DeleteAccountResponse"}""")
    }

    private fun MockRequestHandleScope.sendOobCode(fields: Map<String, String>): HttpResponseData {
        if (fields["requestType"] == "VERIFY_EMAIL") {
            return withUser(fields.getValue("idToken")) { user ->
                mails += "VERIFY_EMAIL ${user.email}"
                ok("""{"email":"${user.email}"}""")
            }
        }
        val email = fields.getValue("email")
        if (users.none { it.email == email }) {
            return if (isEnumerationProtected) ok("""{"email":"$email"}""") else reject("EMAIL_NOT_FOUND")
        }
        mails += "PASSWORD_RESET $email"
        return ok("""{"email":"$email"}""")
    }

    private fun MockRequestHandleScope.refresh(refreshToken: String): HttpResponseData {
        val owner = refreshTokens[refreshToken]
        val rejection = refreshRejections[refreshToken] ?: owner?.let(refreshRejections::get)
        if (rejection != null) return reject(rejection.message, rejection.status)
        val uid = owner ?: return reject("INVALID_REFRESH_TOKEN")
        if (users.none { it.uid == uid }) return reject("USER_NOT_FOUND")
        return ok(
            """{"id_token":"${issue(idTokens, "id", uid)}","refresh_token":"${issue(refreshTokens, "refresh", uid)}",""" +
                """"expires_in":"3600","user_id":"$uid"}""",
        )
    }

    private fun MockRequestHandleScope.withUser(idToken: String, answer: (User) -> HttpResponseData): HttpResponseData {
        val uid = idTokens[idToken] ?: return reject("INVALID_ID_TOKEN")
        val user = users.firstOrNull { it.uid == uid } ?: return reject("USER_NOT_FOUND")
        return answer(user)
    }

    private fun issue(tokens: MutableMap<String, String>, kind: String, uid: String): String =
        "$kind-token-${++issued}".also { tokens[it] = uid }

    private fun MockRequestHandleScope.ok(body: String) = respond(body, HttpStatusCode.OK)

    private fun MockRequestHandleScope.reject(message: String, status: Int = 400) =
        respond("""{"error":{"code":$status,"message":"$message"}}""", HttpStatusCode.fromValue(status))

    companion object {
        const val PASSWORD = "correct-password"
    }
}
