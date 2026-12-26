package de.felixlf.gradingscale2.spike.s0

private val token = Regex("auth=[^&\\s\\]\"']+")
private val instanceHost = Regex("[A-Za-z0-9.-]+\\.(firebasedatabase\\.app|firebaseio\\.com)")

/** Exception messages carry the URL, and the URL carries the token and the instance. */
fun redact(text: String): String = text.replace(token, "auth=***").replace(instanceHost, "<instance>")
