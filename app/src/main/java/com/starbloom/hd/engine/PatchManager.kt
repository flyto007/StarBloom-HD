package com.starbloom.hd.engine

import android.content.Context
import com.starbloom.hd.core.PatchStatusParser
import java.io.File

/**
 * High-level root operations for the native-resolution watcher. Every script
 * interpolated here consists only of constants, validated numbers or packages
 * from [SUPPORTED_PACKAGES]; no user input is passed to the shell.
 */
class PatchManager(private val context: Context) {

    /** Copies the daemon asset into app-private cache and returns the file. */
    fun copyDaemonAssetToCache(): File {
        val out = File(context.cacheDir, "patchd.sh")
        context.assets.open(ASSET_NAME).use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        }
        out.setReadable(true, false)
        return out
    }

    /**
     * Deploys the watcher, writes a new validated config and starts a fresh
     * daemon. Optionally force-stops the running game first so the new render
     * target is used from process start.
     */
    fun enable(width: Int, height: Int, forceStopPackage: String?): RootResult {
        if (width !in MIN_SIDE..MAX_SIDE || height !in MIN_SIDE..MAX_SIDE ||
            width % 2 != 0 || height % 2 != 0
        ) {
            return RootResult(-1, "", error = "目标分辨率参数无效")
        }
        val stopPkg = validatedPackage(forceStopPackage)
        val asset = copyDaemonAssetToCache()
        val qAsset = shellSingleQuote(asset.absolutePath)
        val script = buildString {
            appendLine("BASE=$REMOTE_DIR")
            appendLine("mkdir -p \"\$BASE\" && chmod 700 \"\$BASE\" || { echo STARBLOOM=mkdir_failed; exit 2; }")
            appendLine(killDaemonSnippet())
            appendLine("sleep 0.2")
            if (stopPkg != null) {
                appendLine("am force-stop $stopPkg >/dev/null 2>&1")
                appendLine("echo FORCE_STOP=$stopPkg")
            }
            appendLine("cp '$qAsset' \"\$BASE/patchd.sh\" || { echo STARBLOOM=copy_failed; exit 3; }")
            appendLine("chmod 700 \"\$BASE/patchd.sh\" || { echo STARBLOOM=chmod_failed; exit 3; }")
            appendLine("rm -f \"\$BASE/applied_pid\" \"\$BASE/mismatch_pid\" \"\$BASE/status\" \"\$BASE/status.tmp\" \"\$BASE/config.tmp\"")
            appendLine("printf '%s\\n%s\\n' $width $height > \"\$BASE/config.tmp\" && mv \"\$BASE/config.tmp\" \"\$BASE/config\" || { echo STARBLOOM=config_failed; exit 4; }")
            appendLine("chmod 600 \"\$BASE/config\" 2>/dev/null")
            appendLine("trap '' HUP")
            appendLine("( sh \"\$BASE/patchd.sh\" --daemon >/dev/null 2>&1 ) &")
            appendLine("echo \$! > \"\$BASE/daemon.pid\"")
            appendLine("sleep 0.35")
            appendLine("echo STARBLOOM=enabled")
        }
        return root().runScript("enable", script, 30)
    }

    /** Stops the daemon and removes config/state so the next game start is stock. */
    fun disable(forceStopPackage: String?): RootResult {
        val stopPkg = validatedPackage(forceStopPackage)
        val script = buildString {
            appendLine("BASE=$REMOTE_DIR")
            appendLine("mkdir -p \"\$BASE\" 2>/dev/null")
            appendLine(killDaemonSnippet())
            if (stopPkg != null) {
                appendLine("am force-stop $stopPkg >/dev/null 2>&1")
                appendLine("echo FORCE_STOP=$stopPkg")
            }
            appendLine("sleep 0.15")
            appendLine("rm -f \"\$BASE/config\" \"\$BASE/config.tmp\" \"\$BASE/applied_pid\" \"\$BASE/mismatch_pid\" \"\$BASE/status\" \"\$BASE/status.tmp\" \"\$BASE/daemon.pid\"")
            appendLine("sleep 0.3")
            appendLine("rm -f \"\$BASE/status\" \"\$BASE/status.tmp\" \"\$BASE/daemon.pid\"")
            appendLine("echo STARBLOOM=disabled")
        }
        return root().runScript("disable", script, 25)
    }

    /**
     * Re-launches the daemon for an existing config (used after boot or if the
     * daemon was killed). Never touches a running daemon's script file.
     */
    fun ensureDaemonRunning(copyAsset: Boolean = true): RootResult {
        val assetArg: File? = if (copyAsset) {
            runCatching { copyDaemonAssetToCache() }.getOrNull()
        } else {
            null
        }
        val script = buildString {
            appendLine("BASE=$REMOTE_DIR")
            appendLine("[ -f \"\$BASE/config\" ] || { echo STARBLOOM=idle_no_config; exit 0; }")
            appendLine("if [ -f \"\$BASE/daemon.pid\" ]; then")
            appendLine("  DP=\$(cat \"\$BASE/daemon.pid\" 2>/dev/null)")
            appendLine("  case \"\$DP\" in ''|*[!0-9]*) ;; *)")
            appendLine("    if kill -0 \"\$DP\" 2>/dev/null && grep -q 'starbloom_hd/patchd.sh' \"/proc/\$DP/cmdline\" 2>/dev/null; then echo STARBLOOM=already_running; exit 0; fi ;;")
            appendLine("  esac")
            appendLine("fi")
            appendLine("mkdir -p \"\$BASE\" && chmod 700 \"\$BASE\"")
            if (assetArg != null) {
                val q = shellSingleQuote(assetArg.absolutePath)
                appendLine("cp '$q' \"\$BASE/patchd.sh\" && chmod 700 \"\$BASE/patchd.sh\" || { echo STARBLOOM=deploy_failed; exit 3; }")
            } else {
                appendLine("[ -f \"\$BASE/patchd.sh\" ] || { echo STARBLOOM=missing_script; exit 3; }")
            }
            appendLine(killStraySnippet())
            appendLine("rm -f \"\$BASE/applied_pid\" \"\$BASE/status.tmp\"")
            appendLine("trap '' HUP")
            appendLine("( sh \"\$BASE/patchd.sh\" --daemon >/dev/null 2>&1 ) &")
            appendLine("echo \$! > \"\$BASE/daemon.pid\"")
            appendLine("sleep 0.3")
            appendLine("echo STARBLOOM=daemon_started")
        }
        return root().runScript("ensure_daemon", script, 25)
    }

    /** Reads live daemon/config markers followed by the daemon's latest status. */
    fun probeStatus(): RootResult {
        val script = """
            BASE=$REMOTE_DIR
            if [ -f "${'$'}BASE/daemon.pid" ]; then
              DP=${'$'}(cat "${'$'}BASE/daemon.pid" 2>/dev/null)
              case "${'$'}DP" in ''|*[!0-9]*) echo ALIVE=0 ;; *)
                if kill -0 "${'$'}DP" 2>/dev/null; then echo ALIVE=1; else echo ALIVE=0; fi ;;
              esac
            else
              echo ALIVE=0
            fi
            if [ -f "${'$'}BASE/config" ]; then
              echo CONFIG=1
              { read -r RW; read -r RH; } < "${'$'}BASE/config"
              echo TARGET_W=${'$'}RW
              echo TARGET_H=${'$'}RH
            else
              echo CONFIG=0
            fi
            LIVE_PID=""
            LIVE_PKG=""
            for LP in ${PatchManager.SUPPORTED_PACKAGES.joinToString(" ")}; do
              Q=${'$'}(pidof "${'$'}LP" 2>/dev/null | awk '{print ${'$'}1}')
              if [ -n "${'$'}Q" ]; then LIVE_PID="${'$'}Q"; LIVE_PKG="${'$'}LP"; break; fi
            done
            echo LIVE_GAME_PID=${'$'}LIVE_PID
            echo LIVE_GAME_PKG=${'$'}LIVE_PKG
            [ -f "${'$'}BASE/status" ] && cat "${'$'}BASE/status"
            exit 0
        """.trimIndent()
        return root().runScript("probe", script, 15)
    }

    fun parseProbe(result: RootResult) = PatchStatusParser.parse(result.output)

    private fun root(): RootShell = RootShellHolder.get(context)

    private fun killDaemonSnippet(): String = """
        if [ -f "${'$'}BASE/daemon.pid" ]; then
          OLD_PID=${'$'}(cat "${'$'}BASE/daemon.pid" 2>/dev/null)
          case "${'$'}OLD_PID" in ''|*[!0-9]*) ;; *) kill "${'$'}OLD_PID" 2>/dev/null ;; esac
        fi
        for f in /proc/[0-9]*/cmdline; do
          if grep -q 'starbloom_hd/patchd.sh' "${'$'}f" 2>/dev/null; then
            p=${'$'}{f#/proc/}; p=${'$'}{p%/cmdline}; kill "${'$'}p" 2>/dev/null
          fi
        done
    """.trimIndent()

    private fun killStraySnippet(): String = """
        for f in /proc/[0-9]*/cmdline; do
          if grep -q 'starbloom_hd/patchd.sh' "${'$'}f" 2>/dev/null; then
            p=${'$'}{f#/proc/}; p=${'$'}{p%/cmdline}; kill "${'$'}p" 2>/dev/null
          fi
        done
    """.trimIndent()

    private fun validatedPackage(pkg: String?): String? =
        pkg?.takeIf { it in SUPPORTED_PACKAGES }

    private fun shellSingleQuote(value: String): String = value.replace("'", "'\\''")

    companion object {
        const val REMOTE_DIR = "/data/adb/starbloom_hd"
        const val ASSET_NAME = "patchd.sh"
        const val MIN_SIDE = 480
        const val MAX_SIDE = 4096
        const val PREFERRED_PACKAGE = "com.miHoYo.Planet"
        val SUPPORTED_PACKAGES: List<String> = listOf(
            "com.miHoYo.Planet",
            "com.miHoYo.Planet.bilibili",
            "com.miHoYo.Planet.bili",
            "com.HoYoverse.Planet",
            "gg.com.HoYoverse.Planet"
        )
    }
}

/** Keeps one RootShell (and its granted su mode) per process. */
object RootShellHolder {
    @Volatile
    private var instance: RootShell? = null

    fun get(context: Context): RootShell {
        return instance ?: synchronized(this) {
            instance ?: RootShell(context.applicationContext).also { instance = it }
        }
    }
}
