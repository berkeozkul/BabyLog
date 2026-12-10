package com.berkeozkul.babylog.security

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthentication
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import kotlin.coroutines.resume

@OptIn(ExperimentalForeignApi::class)
actual object Biometric {
    actual fun available(): Boolean = LAContext().canEvaluatePolicy(LAPolicyDeviceOwnerAuthentication, null)

    actual suspend fun authenticate(reason: String): Boolean {
        val ctx = LAContext()
        if (!ctx.canEvaluatePolicy(LAPolicyDeviceOwnerAuthentication, null)) return false
        return suspendCancellableCoroutine { cont ->
            ctx.evaluatePolicy(LAPolicyDeviceOwnerAuthentication, reason) { ok, _ ->
                dispatch_async(dispatch_get_main_queue()) { if (cont.isActive) cont.resume(ok) }
            }
        }
    }
}
