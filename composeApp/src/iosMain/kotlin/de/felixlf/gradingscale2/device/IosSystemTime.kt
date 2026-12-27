package de.felixlf.gradingscale2.device

import platform.UIKit.UIApplication
import platform.UIKit.UIBackgroundTaskInvalid

/** Both calls are allowed on any thread. iOS calls the handler on the main thread. */
internal class IosSystemTime : SystemTime {
    override fun begin(onOver: () -> Unit): ULong? =
        UIApplication.sharedApplication.beginBackgroundTaskWithExpirationHandler(onOver).takeIf { it != UIBackgroundTaskInvalid }

    override fun end(id: ULong) = UIApplication.sharedApplication.endBackgroundTask(id)
}
