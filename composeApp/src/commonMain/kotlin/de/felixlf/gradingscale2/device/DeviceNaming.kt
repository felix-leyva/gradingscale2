package de.felixlf.gradingscale2.device

import de.felixlf.gradingscale2.entities.sync.device.DeviceDescription
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind

/**
 * **What a device may be called in its account: its model or its system, never a name that the user typed.** The name goes to
 * the server and to all devices of the account, and what people call their devices often holds their own name or the inventory
 * number of a school. This is the only place that decides it; the platforms only hand in what is asked for here, so none of them
 * may read the name of the device, the host or the user.
 *
 * Two computers with the same system look the same. That was accepted for it (#119, question 1).
 */
internal object DeviceNaming {
    private const val TABLET_WIDTH_DP = 600

    /** `Build.UNKNOWN`. */
    private const val NOT_SET = "unknown"

    /** Without the version, so that an update does not look like another device. */
    private val systems = listOf("Windows", "Mac", "Linux")

    /** Safari last, because all others claim to be it, and Edge before Chrome for the same reason. */
    private val browserMarks = mapOf(
        "Edge" to listOf("Edg/", "EdgA/", "EdgiOS/"),
        "Firefox" to listOf("Firefox/", "FxiOS/"),
        "Chrome" to listOf("Chrome/", "CriOS/"),
        "Safari" to listOf("Safari/"),
    )

    /** [model] is often only a number, so the maker goes first, unless the model says it already or is a Pixel. */
    fun android(manufacturer: String, model: String, smallestWidthDp: Int): DeviceDescription {
        val maker = manufacturer.trim().takeUnless { it == NOT_SET }.orEmpty()
        val type = model.trim().takeUnless { it == NOT_SET }.orEmpty()
        val saysItAll = maker.equals("Google", ignoreCase = true) || type.startsWith(maker, ignoreCase = true)
        val name = if (saysItAll && type.isNotEmpty()) type else "${maker.replaceFirstChar(Char::uppercaseChar)} $type"
        return DeviceDescription(name, if (smallestWidthDp >= TABLET_WIDTH_DP) DeviceKind.Tablet else DeviceKind.Phone)
    }

    /** [model] is "iPhone" or "iPad", not the exact type. */
    fun apple(model: String) = DeviceDescription(model, if (model.startsWith("iPad")) DeviceKind.Tablet else DeviceKind.Phone)

    fun desktop(osName: String?): DeviceDescription {
        val name = systems.firstOrNull { osName.orEmpty().startsWith(it, ignoreCase = true) }
        return DeviceDescription(name, DeviceKind.Computer)
    }

    fun browser(userAgent: String): DeviceDescription {
        val name = browserMarks.entries.firstOrNull { (_, marks) -> marks.any { it in userAgent } }?.key
        return DeviceDescription(name, DeviceKind.Browser)
    }
}
