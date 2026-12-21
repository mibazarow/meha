package com.andharness.ru.data.shizuku

import android.content.pm.PackageManager
import android.util.Log
import com.andharness.ru.domain.permission.SpecialAccess
import rikka.shizuku.Shizuku
import java.io.InputStream
import java.util.concurrent.TimeUnit

/**
 * Thin, failure-safe wrapper around the optional Shizuku bridge (ADB / wireless-debugging shell).
 *
 * Shizuku is NOT required by the app: every other tool works without it. When the user has the
 * Shizuku app running and grants this app access, [Shizuku.newProcess] can run shell commands with
 * ADB (shell) privileges — enabling actions ordinary apps cannot do (airplane mode, mobile data,
 * hotspot, force-stop, secure settings, …). Without the binder or without the grant, every method
 * degrades honestly: [isBinderAlive] / [isGranted] return false and [runShell] reports why.
 *
 * References:
 * - Shizuku API (`Shizuku.pingBinder`, `checkSelfPermission`, `newProcess`):
 *   https://github.com/RikkaApps/Shizuku-API
 */
object ShizukuBridge {

    /** Max characters kept from each of stdout/stderr of one shell command. */
    const val MAX_OUTPUT_CHARS = 128_000

    /** Default wall-clock cap for one shell command. */
    const val DEFAULT_TIMEOUT_MS = 60_000L

    data class ShellResult(
        val exitCode: Int?,
        val stdout: String,
        val stderr: String,
        val timedOut: Boolean,
        val error: String? = null,
    )

    private const val TAG = "AndharnessShizuku"

    /** True when the Shizuku service binder is reachable (the app is installed and running). */
    fun isBinderAlive(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    /** Shizuku version reported by the running service, or null when unavailable. */
    fun version(): String? = runCatching {
        if (!isBinderAlive()) null else Shizuku.getVersion().toString()
    }.getOrNull()

    /**
     * Starts a remote shell process through Shizuku. `Shizuku.newProcess` is private in the public
     * API jar (it is part of Shizuku's own protocol, used by its sample terminal), so it is invoked
     * reflectively; it is our own bundled library class, never a hidden platform API.
     */
    private fun newRemoteProcess(command: String): Process {
        val method = Shizuku::class.java.declaredMethods.firstOrNull { candidate ->
            candidate.name == "newProcess" && candidate.parameterTypes.size == 3
        } ?: throw IllegalStateException("В этой версии Shizuku нет метода newProcess")
        method.isAccessible = true
        val result = method.invoke(null, arrayOf("sh", "-c", command), null, null)
        return result as? Process
            ?: throw IllegalStateException("Shizuku вернул неожиданный тип процесса")
    }

    /** True when the Shizuku binder is alive AND this app has been granted Shizuku access. */
    fun isGranted(): Boolean = runCatching {
        isBinderAlive() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    /**
     * Runs [command] through `sh -c` with Shizuku (ADB shell) privileges. Reads stdout/stderr on
     * worker threads, enforces [timeoutMs] (destroying the process on expiry), bounds captured
     * output and never throws: every failure is an honest [ShellResult.error].
     */
    fun runShell(command: String, timeoutMs: Long = DEFAULT_TIMEOUT_MS): ShellResult {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) {
            return ShellResult(null, "", "", timedOut = false, error = "Пустая команда.")
        }
        if (!isBinderAlive()) {
            return ShellResult(
                null, "", "", timedOut = false,
                error = "Shizuku не запущен: установи приложение Shizuku и запусти службу (ADB/беспроводная отладка)."
            )
        }
        if (!isGranted()) {
            return ShellResult(
                null, "", "", timedOut = false,
                error = "PERMISSION_REQUIRED:${SpecialAccess.SHIZUKU}"
            )
        }
        var process: Process? = null
        return try {
            process = newRemoteProcess(trimmed)
            val out = StringBuilder()
            val err = StringBuilder()
            val tOut = Thread { drain(process.inputStream, out) }.apply { isDaemon = true; start() }
            val tErr = Thread { drain(process.errorStream, err) }.apply { isDaemon = true; start() }
            val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                runCatching { process.destroyForcibly() }
                process.waitFor(2, TimeUnit.SECONDS)
                tOut.join(500)
                tErr.join(500)
                val minutes = timeoutMs / 60_000
                val seconds = (timeoutMs % 60_000) / 1000
                return ShellResult(
                    exitCode = null, stdout = out.toString(), stderr = err.toString(),
                    timedOut = true,
                    error = "Команда не завершилась за ${if (minutes > 0) "${minutes}м " else ""}${seconds}с и была прервана."
                )
            }
            tOut.join(1_000)
            tErr.join(1_000)
            ShellResult(process.exitValue(), out.toString(), err.toString(), timedOut = false)
        } catch (e: SecurityException) {
            ShellResult(null, "", "", timedOut = false, error = "Shizuku отказал в доступе: ${e.message}")
        } catch (e: Exception) {
            Log.w(TAG, "Shizuku shell failed", e)
            ShellResult(null, "", "", timedOut = false, error = "Ошибка выполнения через Shizuku: ${e.message}")
        } finally {
            runCatching { process?.destroy() }
        }
    }

    private fun drain(input: InputStream, sink: StringBuilder) {
        runCatching {
            input.bufferedReader().use { reader ->
                val buf = CharArray(4096)
                var total = 0
                while (true) {
                    val read = reader.read(buf)
                    if (read < 0) break
                    if (total < MAX_OUTPUT_CHARS) {
                        val keep = minOf(read, MAX_OUTPUT_CHARS - total)
                        sink.append(buf, 0, keep)
                        total += keep
                    }
                }
            }
        }
    }
}
