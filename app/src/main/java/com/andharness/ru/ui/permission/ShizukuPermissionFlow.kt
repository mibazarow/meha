package com.andharness.ru.ui.permission

import android.content.pm.PackageManager
import com.andharness.ru.data.shizuku.ShizukuBridge
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/**
 * Requests Shizuku access from the chat screen. Shizuku shows its own permission dialog (not a
 * system settings screen); the result arrives through a process-wide listener. Bounded to
 * [TIMEOUT_MS] and failure-safe: no Shizuku binder or an exception resolves to `false`, so the
 * orchestrator's permission gate is always answered and never hangs.
 */
object ShizukuPermissionFlow {

    private const val REQUEST_CODE = 0x5348 // "SH"
    private const val TIMEOUT_MS = 60_000L

    /** Suspends until the user answers the Shizuku dialog; true = granted. Call from the main thread. */
    suspend fun request(): Boolean {
        if (!ShizukuBridge.isBinderAlive()) return false
        if (ShizukuBridge.isGranted()) return true
        return withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                val done = AtomicBoolean(false)
                lateinit var listener: Shizuku.OnRequestPermissionResultListener
                fun finish(granted: Boolean) {
                    if (done.compareAndSet(false, true)) {
                        runCatching { Shizuku.removeRequestPermissionResultListener(listener) }
                        if (cont.isActive) cont.resume(granted)
                    }
                }
                listener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
                    if (requestCode == REQUEST_CODE) {
                        finish(grantResult == PackageManager.PERMISSION_GRANTED)
                    }
                }
                cont.invokeOnCancellation {
                    if (done.compareAndSet(false, true)) {
                        runCatching { Shizuku.removeRequestPermissionResultListener(listener) }
                    }
                }
                try {
                    Shizuku.addRequestPermissionResultListener(listener)
                    Shizuku.requestPermission(REQUEST_CODE)
                } catch (e: Exception) {
                    finish(false)
                }
            }
        } ?: false
    }
}
