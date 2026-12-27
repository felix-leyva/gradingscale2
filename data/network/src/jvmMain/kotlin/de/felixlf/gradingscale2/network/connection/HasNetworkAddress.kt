package de.felixlf.gradingscale2.network.connection

import java.net.InetAddress
import java.net.NetworkInterface

/**
 * Sends nothing. An address that reaches further than the own cable is asked for, because a Mac keeps interfaces up without any
 * connection. A virtual one (VPN, docker) has such an address too and can hide that the network was gone.
 */
internal fun hasNetworkAddress(): Boolean = NetworkInterface.getNetworkInterfaces().asSequence()
    .filter { it.isUp }
    .flatMap { it.inetAddresses.asSequence() }
    .any(InetAddress::reachesTheNetwork)

internal fun InetAddress.reachesTheNetwork(): Boolean = !isLoopbackAddress && !isLinkLocalAddress && !isAnyLocalAddress
