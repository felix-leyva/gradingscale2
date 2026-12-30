import java.net.URI

/** The addresses of the computer that runs the app; 10.0.2.2 is what an Android emulator calls it. */
internal object ThisComputer {
    private val hosts = setOf("127.0.0.1", "localhost", "10.0.2.2", "[::1]")
    private val schemes = setOf("http", "https")

    fun isHostOf(address: URI): Boolean =
        address.scheme?.lowercase() in schemes && address.host?.lowercase() in hosts && address.rawUserInfo == null
}
