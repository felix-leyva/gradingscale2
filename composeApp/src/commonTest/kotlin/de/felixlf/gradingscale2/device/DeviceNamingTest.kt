package de.felixlf.gradingscale2.device

import de.felixlf.gradingscale2.entities.sync.device.DeviceKind
import kotlin.test.Test
import kotlin.test.assertEquals

class DeviceNamingTest {
    @Test
    fun a_phone_is_its_model_with_the_maker_where_that_helps() = mapOf(
        ("Google" to "Pixel 8") to "Pixel 8",
        ("samsung" to "SM-G991B") to "Samsung SM-G991B",
        ("OnePlus" to "ONEPLUS A6003") to "ONEPLUS A6003",
        ("HTC" to "HTC One") to "HTC One",
        (" motorola " to " moto g ") to "Motorola moto g",
        ("Xiaomi" to "") to "Xiaomi",
        ("Google" to " ") to "Google",
        ("" to "A1") to "A1",
        ("unknown" to "A1") to "A1",
        ("Xiaomi" to "unknown") to "Xiaomi",
        ("unknown" to "unknown") to null,
        ("" to " ") to null,
    ).forEach { (build, name) ->
        assertEquals(name, DeviceNaming.android(build.first, build.second, smallestWidthDp = 411).name, "$build")
    }

    @Test
    fun a_wide_android_device_is_a_tablet() = assertEquals(
        listOf(DeviceKind.Phone, DeviceKind.Phone, DeviceKind.Tablet, DeviceKind.Tablet),
        listOf(0, 599, 600, 800).map { DeviceNaming.android("Google", "Pixel", it).kind },
    )

    @Test
    fun apple_says_what_it_is() = assertEquals(
        listOf("iPhone" to DeviceKind.Phone, "iPad" to DeviceKind.Tablet, "iPod touch" to DeviceKind.Phone, null to DeviceKind.Phone),
        listOf("iPhone", "iPad", "iPod touch", "").map { DeviceNaming.apple(it).run { name to kind } },
    )

    @Test
    fun a_computer_is_its_system_without_the_version() = assertEquals(
        listOf("Windows", "Windows", "Mac", "Linux", null, null, null),
        listOf("Windows 11", "windows 10", "Mac OS X", "Linux", "SunOS", "", null).map { osName ->
            DeviceNaming.desktop(osName).also { assertEquals(DeviceKind.Computer, it.kind) }.name
        },
    )

    /** Every browser names others too. */
    @Test
    fun a_browser_is_the_one_that_it_is() = mapOf(
        "$MAC $WEBKIT Chrome/140.0.0.0 Safari/537.36 Edg/140.0.0.0" to "Edge",
        "$IPHONE $WEBKIT Version/17.0 EdgiOS/140.0 Mobile/15E148 Safari/605.1.15" to "Edge",
        "$ANDROID $WEBKIT Chrome/140.0.0.0 Mobile Safari/537.36 EdgA/140.0.0.0" to "Edge",
        "$MAC $WEBKIT Chrome/140.0.0.0 Safari/537.36" to "Chrome",
        "$IPHONE $WEBKIT CriOS/140.0 Mobile/15E148 Safari/604.1" to "Chrome",
        "Mozilla/5.0 (X11; Linux x86_64; rv:140.0) Gecko/20100101 Firefox/140.0" to "Firefox",
        "$IPHONE $WEBKIT FxiOS/140.0 Mobile/15E148 Safari/605.1.15" to "Firefox",
        "$MAC $WEBKIT Version/18.0 Safari/605.1.15" to "Safari",
        "curl/8.0" to null,
        "" to null,
    ).forEach { (userAgent, name) ->
        val described = DeviceNaming.browser(userAgent)
        assertEquals(name to DeviceKind.Browser, described.name to described.kind, userAgent)
    }

    private companion object {
        const val MAC = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7)"
        const val IPHONE = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X)"
        const val ANDROID = "Mozilla/5.0 (Linux; Android 10; K)"
        const val WEBKIT = "AppleWebKit/605.1.15 (KHTML, like Gecko)"
    }
}
