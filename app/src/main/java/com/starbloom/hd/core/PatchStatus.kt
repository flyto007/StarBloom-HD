package com.starbloom.hd.core

enum class PatchRunState(val wire: String, val label: String) {
    DISABLED("disabled", "未开启"),
    WAITING_GAME("waiting_for_game", "守护中 · 等待游戏启动"),
    APPLIED("applied", "已生效 · 指令校验通过"),
    ALREADY("applied_already", "已生效 · 当前进程已打补丁"),
    MISMATCH("fingerprint_mismatch", "已拦截 · 游戏版本不匹配"),
    NO_LIBRARY("waiting_for_libunity", "等待 libunity.so 加载"),
    WRITE_FAILED("write_failed", "写入失败 · 已停止"),
    UNKNOWN("unknown", "状态未知");

    companion object {
        fun fromWire(value: String?): PatchRunState =
            entries.firstOrNull { it.wire == value } ?: UNKNOWN
    }
}

/**
 * Snapshot returned by the root daemon. [alive] and [configPresent] are
 * measured live by the status probe rather than trusted from a stale file.
 */
data class PatchStatus(
    val alive: Boolean = false,
    val configPresent: Boolean = false,
    val targetWidth: Int = 0,
    val targetHeight: Int = 0,
    val gameRunning: Boolean = false,
    val pid: Int? = null,
    val gamePackage: String? = null,
    val libunityBase: String? = null,
    val state: PatchRunState = PatchRunState.DISABLED,
    val detail: String = "",
    val updatedEpochSeconds: Long = 0L
) {
    val enabled: Boolean get() = configPresent
    val matchedTarget: Boolean get() = targetWidth > 0 && targetHeight > 0
}

object PatchStatusParser {
    fun parse(raw: String): PatchStatus {
        val map = HashMap<String, String>()
        for (line in raw.lineSequence()) {
            val trimmed = line.trim()
            val eq = trimmed.indexOf('=')
            if (eq <= 0) continue
            val key = trimmed.substring(0, eq).trim()
            val value = trimmed.substring(eq + 1).trim()
            if (key.isNotEmpty() && key.all { it.isLetterOrDigit() || it == '_' }) {
                map[key] = value
            }
        }
        val targetW = map["TARGET_W"]?.toIntOrNull() ?: map["RES_W"]?.toIntOrNull() ?: 0
        val targetH = map["TARGET_H"]?.toIntOrNull() ?: map["RES_H"]?.toIntOrNull() ?: 0
        val alive = map["ALIVE"]?.let { it == "1" } ?: (map["DAEMON"] == "1")
        val configPresent = when {
            map.containsKey("CONFIG") -> map["CONFIG"] == "1"
            else -> map["ENABLED"] == "1"
        }
        val statePid = map["PID"]?.toIntOrNull()?.takeIf { it > 0 }
        val statePkg = map["GAME_PKG"]?.takeIf { it.isNotBlank() }
        val hasLiveProbe = map.containsKey("LIVE_GAME_PID")
        val livePid = map["LIVE_GAME_PID"]?.toIntOrNull()?.takeIf { it > 0 }
        val livePkg = map["LIVE_GAME_PKG"]?.takeIf { it.isNotBlank() }
        // Prefer the live pidof probe. If it cannot see processes (some restrictive
        // root helpers) but the live daemon itself reports a current game PID, use
        // that fresh daemon status. A stale status file (ALIVE=0) is never trusted.
        val daemonReportsGame = alive && map["GAME_RUNNING"] == "1" && statePid != null
        val useLiveValue = !hasLiveProbe || livePid != null || !daemonReportsGame
        val running = if (useLiveValue) {
            if (hasLiveProbe) livePid != null else map["GAME_RUNNING"] == "1"
        } else {
            true
        }
        return PatchStatus(
            alive = alive && configPresent,
            configPresent = configPresent,
            targetWidth = targetW,
            targetHeight = targetH,
            gameRunning = running,
            pid = if (useLiveValue) (if (hasLiveProbe) livePid else statePid) else statePid,
            gamePackage = if (useLiveValue) (if (hasLiveProbe) livePkg else statePkg) else statePkg,
            libunityBase = map["UBASE"]?.takeIf { it.isNotBlank() && it != "0" },
            state = if (configPresent) PatchRunState.fromWire(map["PATCH"]) else PatchRunState.DISABLED,
            detail = map["DETAIL"].orEmpty(),
            updatedEpochSeconds = map["UPDATED"]?.toLongOrNull() ?: 0L
        )
    }

    fun format(status: PatchStatus): String = buildString {
        appendLine("ALIVE=${if (status.alive) 1 else 0}")
        appendLine("CONFIG=${if (status.configPresent) 1 else 0}")
        appendLine("TARGET_W=${status.targetWidth}")
        appendLine("TARGET_H=${status.targetHeight}")
        appendLine("GAME_RUNNING=${if (status.gameRunning) 1 else 0}")
        if (status.pid != null) appendLine("PID=${status.pid}")
        if (status.gamePackage != null) appendLine("GAME_PKG=${status.gamePackage}")
        if (status.libunityBase != null) appendLine("UBASE=${status.libunityBase}")
        appendLine("PATCH=${status.state.wire}")
        appendLine("DETAIL=${status.detail}")
        appendLine("UPDATED=${status.updatedEpochSeconds}")
    }
}
