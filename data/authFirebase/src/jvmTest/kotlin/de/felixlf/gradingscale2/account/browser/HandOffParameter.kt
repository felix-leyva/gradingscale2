package de.felixlf.gradingscale2.account.browser

import java.net.URI

internal fun URI.parameter(name: String): String =
    rawFragment.split('&').first { it.startsWith("$name=") }.substringAfter('=')

internal fun URI.port(): Int = parameter("port").toInt()
