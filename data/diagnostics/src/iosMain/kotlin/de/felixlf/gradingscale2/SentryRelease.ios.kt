package de.felixlf.gradingscale2

import platform.Foundation.NSBundle

internal actual fun sentryRelease(): String? {
    val bundle = NSBundle.mainBundle
    val version = bundle.objectForInfoDictionaryKey("CFBundleShortVersionString")
    val build = bundle.objectForInfoDictionaryKey("CFBundleVersion")
    return "${bundle.bundleIdentifier}@$version+$build"
}
