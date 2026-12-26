package de.felixlf.gradingscale2.secrets

/** [id] is part of the file format: never renumber, only add. */
internal enum class KeyProtection(val id: Byte) {
    WindowsDpapi(1),
    MacosKeychain(2),
    SecretService(3),
    OwnerOnlyFile(4),
}
