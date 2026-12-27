package de.felixlf.gradingscale2.entities.sync.device

/**
 * A device of the account, as its entry on the server describes it. [lastSeen] is server time: of the entry, or of the
 * device's last upload if that was later. Without a [name] say "another device".
 */
data class AccountDevice(
    val id: String,
    val name: String?,
    val kind: DeviceKind?,
    val lastSeen: Long,
) {
    /** A device can be named after its owner, and this is part of answers that get printed. */
    override fun toString(): String = "AccountDevice(id=$id, kind=$kind, lastSeen=$lastSeen)"
}
