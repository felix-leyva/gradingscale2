package de.felixlf.gradingscale2.entities.sync.store

import de.felixlf.gradingscale2.SelectDevices
import de.felixlf.gradingscale2.entities.sync.device.AccountDevice
import de.felixlf.gradingscale2.entities.sync.device.DeviceKind

internal fun SelectDevices.toAccountDevice() = AccountDevice(id, name, DeviceKind.of(kind), last_seen)
