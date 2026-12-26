package de.felixlf.gradingscale2.entities.sync

private val deviceIdCharacters = Regex("[A-Za-z0-9_-]+")

/**
 * A device id is a key on the server. Digits only would come back as an array index, and other characters are either
 * refused or split the path.
 */
fun requireSyncDeviceId(deviceId: String) {
    require(deviceIdCharacters.matches(deviceId) && !deviceId.all(Char::isDigit)) { "Not usable as a device id" }
}
