package com.starbloom.hd.engine

import android.content.Context
import android.util.Log
import com.starbloom.hd.BuildConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit

data class RootResult(
    val code: Int,
    val output: String,
    val timedOut: Boolean = false,
    val error: String = ""
) {
    val ok: Boolean get() = !timedOut && error.isEmpty() && code == 0
}

sealed interface RootCheck {
    data class Granted(val mode: SuMode, val uid: Int = 0) : RootCheck
    data class Denied(val reason: String) : RootCheck
}

enum class SuMode(val flag: String, val label: String) {
    MOUNT_NAMESPACE("-M", "su -M"),
    PLAIN("", "su"),
    AOSP("", "su 0（AOSP）")
}

/**
 * Minimal root command runner. It writes each script to app-private cache and
 * asks `su` to run it with the system shell. No third-party root library is used.
 */
class RootShell(private val context: Context) {

    @Volatile
    var mode: SuMode? = null
        private set

    fun resetMode() {
        mode = null
    }

    /** Probes root once, trying mount-namespace mode first and plain su second. */
    @Synchronized
    fun detectRoot(): RootCheck {
        mode?.let { return RootCheck.Granted(it) }
        val candidates = listOf(
            SuMode.MOUNT_NAMESPACE to arrayOf("su", "-M", "-c", "id"),
            SuMode.PLAIN to arrayOf("su", "-c", "id"),
            // AOSP / userdebug su uses `su WHO COMMAND...` instead of Magisk's `su -c`.
            SuMode.AOSP to arrayOf("su", "0", "sh", "-c", "id")
        )
        val failures = mutableListOf<String>()
        for ((candidate, argv) in candidates) {
            val result = execute(argv, timeoutSeconds = 15)
            val combined = (result.output + "\n" + result.error).trim()
            if (BuildConfig.DEBUG) {
                Log.d(
                    "StarBloomRoot",
                    "probe ${candidate.label}: code=${result.code} timedOut=${result.timedOut} " +
                        "out=${result.output.replace('\n', ' ').take(160)} err=${result.error.replace('\n', ' ').take(160)}"
                )
            }
            if (!result.timedOut && result.error.isEmpty() && Regex("""uid=0(\(|\b)""").containsMatchIn(combined)) {
                mode = candidate
                return RootCheck.Granted(candidate)
            }
            val reason = when {
                result.timedOut -> "Root 授权超时"
                result.error.isNotEmpty() -> result.error
                else -> combined.lineSequence().firstOrNull()?.take(120) ?: "su 退出码 ${result.code}"
            }
            failures += "${candidate.label}: $reason (exit ${result.code})"
        }
        if (BuildConfig.DEBUG) Log.d("StarBloomRoot", "all probes failed: ${failures.joinToString(" | ")}")
        return RootCheck.Denied(
            "未获得 Root 权限。请确认平板已 Root，并在 Root 管理器中允许「星绘超清」。" +
                if (BuildConfig.DEBUG && failures.isNotEmpty()) "\n调试：${failures.joinToString("；").take(260)}" else ""
        )
    }

    /**
     * Executes [script] as root using the previously granted [mode].
     * Call from a background thread.
     */
    @Synchronized
    fun runScript(tag: String, script: String, timeoutSeconds: Int = 25): RootResult {
        val currentMode = mode ?: return RootResult(-1, "", error = "Root 尚未授权")
        val scriptDir = File(context.cacheDir, "rootops").apply {
            mkdirs()
            // The cache dir itself is app-private. These permissive mode bits let a
            // root helper that runs with euid 0 but without DAC-override caps read
            // the generated script; no other app can reach it through app data.
            setReadable(true, false)
            setExecutable(true, false)
        }
        val scriptFile = File(scriptDir, "$tag.sh")
        return try {
            scriptFile.writeText(script.trimEnd() + "\n", Charsets.UTF_8)
            scriptFile.setReadable(true, false)
            val command = "sh ${scriptFile.absolutePath}"
            val argv = when (currentMode) {
                SuMode.MOUNT_NAMESPACE -> arrayOf("su", "-M", "-c", command)
                SuMode.PLAIN -> arrayOf("su", "-c", command)
                SuMode.AOSP -> arrayOf("su", "0", "sh", "-c", command)
            }
            val result = execute(argv, timeoutSeconds)
            if (BuildConfig.DEBUG) {
                Log.d(
                    "StarBloomRoot",
                    "runScript $tag: code=${result.code} timedOut=${result.timedOut} " +
                        "out=${result.output.replace('\n', ' ').take(160)} err=${result.error.replace('\n', ' ').take(200)}"
                )
            }
            result
        } catch (t: Throwable) {
            RootResult(-1, "", error = "写入 Root 临时脚本失败：${t.message ?: t.javaClass.simpleName}")
        }
    }

    private fun execute(argv: Array<String>, timeoutSeconds: Int): RootResult {
        var process: Process? = null
        return try {
            process = ProcessBuilder(*argv).start()
            val stdout = ByteArrayOutputStream()
            val stderr = ByteArrayOutputStream()
            val outReader = Thread {
                runCatching { process.inputStream.use { it.copyTo(stdout) } }
            }.apply { isDaemon = true; start() }
            val errReader = Thread {
                runCatching { process.errorStream.use { it.copyTo(stderr) } }
            }.apply { isDaemon = true; start() }
            val finished = process.waitFor(timeoutSeconds.toLong(), TimeUnit.SECONDS)
            if (!finished) {
                runCatching { process.destroyForcibly() }
                outReader.join(600)
                errReader.join(600)
                RootResult(
                    code = -1,
                    output = stdout.toString("UTF-8"),
                    timedOut = true,
                    error = "Root 命令超时，请检查 Root 管理器是否已允许本应用"
                )
            } else {
                outReader.join(1200)
                errReader.join(1200)
                RootResult(
                    code = process.exitValue(),
                    output = stdout.toString("UTF-8"),
                    error = stderr.toString("UTF-8").trim()
                )
            }
        } catch (t: Throwable) {
            RootResult(-1, "", error = "无法执行 su：${t.message ?: t.javaClass.simpleName}")
        } finally {
            runCatching { process?.destroy() }
        }
    }
}
