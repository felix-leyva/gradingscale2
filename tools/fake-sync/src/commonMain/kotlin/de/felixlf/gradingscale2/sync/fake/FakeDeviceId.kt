package de.felixlf.gradingscale2.sync.fake

/** What the rules take as `$device`. */
internal object FakeDeviceId {
    private const val LIMIT = 128
    private val characters = Regex("[A-Za-z0-9_-]*[A-Za-z_-][A-Za-z0-9_-]*")

    fun isValid(device: String): Boolean = device.length <= LIMIT && characters.matches(device)
}
