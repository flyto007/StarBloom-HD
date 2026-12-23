package com.starbloom.hd.ui

import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.view.Display
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.starbloom.hd.BuildConfig
import com.starbloom.hd.core.PatchRunState
import com.starbloom.hd.core.PatchStatus
import com.starbloom.hd.core.ResolutionPlan
import com.starbloom.hd.core.ResolutionPlanner
import com.starbloom.hd.core.ResolutionTier
import com.starbloom.hd.data.SettingsStore
import com.starbloom.hd.engine.PatchManager
import com.starbloom.hd.engine.RootCheck
import com.starbloom.hd.engine.RootResult
import com.starbloom.hd.engine.RootShellHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val store = SettingsStore(app)
    private val notifier = PatchNotifier(app)
    private val rootShell = RootShellHolder.get(app)
    private val patchManager = PatchManager(app)

    private val _ui = MutableStateFlow(UiState())
    val ui: StateFlow<UiState> = _ui.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    private val rootMutex = Mutex()
    private var pollingJob: Job? = null
    private var operationJob: Job? = null
    private var lastStatusLogKey = ""
    private var lastRootLogKey = ""
    private var lastNotificationKey = ""

    init {
        notifier.ensureChannel()
        val persisted = store.load()
        val (panelW, panelH) = detectPanelLandscape()
        val tier = ResolutionTier.fromId(persisted.selectedTierId) ?: ResolutionTier.NATIVE
        val game = loadGameInfo()
        val mirror = if (persisted.patchEnabled) {
            PatchStatus(
                alive = false,
                configPresent = true,
                targetWidth = persisted.enabledWidth,
                targetHeight = persisted.enabledHeight,
                state = PatchRunState.WAITING_GAME
            )
        } else {
            PatchStatus()
        }
        val boot = LogEntry(nowLabel(), "系统", "星绘超清 v${BuildConfig.VERSION_NAME} 已启动，正在检测 Root 与显示面板")
        _ui.value = UiState(
            root = RootUi.Checking,
            patch = mirror,
            selectedTier = tier,
            nativePanelWidth = panelW,
            nativePanelHeight = panelH,
            game = game,
            riskAccepted = persisted.riskAccepted,
            notificationsAllowed = notifier.hasPermission(),
            logs = listOf(boot),
            checkedTuneIds = persisted.checkedTuneIds
        )
    }

    // ---------------------------------------------------------------------
    // Lifecycle and polling
    // ---------------------------------------------------------------------

    fun onAppResumed() {
        refreshGameInfo()
        _ui.update { it.copy(notificationsAllowed = notifier.hasPermission()) }
        startPolling()
        val force = _ui.value.root !is RootUi.Ready
        viewModelScope.launch { pollOnce(forceRoot = force) }
    }

    fun onAppPaused() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private fun startPolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = viewModelScope.launch {
            while (isActive) {
                delay(POLL_INTERVAL_MS)
                val state = _ui.value
                if (state.busy) continue
                if (!state.root.isReady) continue // do not repeatedly trigger su prompts
                pollOnce(forceRoot = false)
            }
        }
    }

    /** Manual "重新检测 Root" button. */
    fun refreshRootStatus() {
        if (_ui.value.busy) return
        rootShell.resetMode()
        _ui.update { it.copy(root = RootUi.Checking, rootDetected = false) }
        viewModelScope.launch { pollOnce(forceRoot = true) }
    }

    private suspend fun pollOnce(forceRoot: Boolean) {
        if (_ui.value.busy) return
        rootMutex.withLock {
            if (_ui.value.busy) return@withLock
            val state = _ui.value
            if (!forceRoot && state.root is RootUi.NotReady) return@withLock
            if (forceRoot) {
                _ui.update { it.copy(root = RootUi.Checking) }
            }
            val needRootProbe = forceRoot || state.root !is RootUi.Ready || rootShell.mode == null
            val outcome: PollOutcome = withContext(Dispatchers.IO) {
                if (needRootProbe) {
                    when (val check = rootShell.detectRoot()) {
                        is RootCheck.Denied -> return@withContext PollOutcome.RootDenied(check.reason)
                        is RootCheck.Granted -> Unit
                    }
                }
                val first = patchManager.probeStatus()
                if (!first.ok) {
                    rootShell.resetMode()
                    return@withContext PollOutcome.ProbeFailed(describeRootFailure(first))
                }
                var status = patchManager.parseProbe(first)
                if (status.configPresent && !status.alive) {
                    appendLog("守护", "发现已保存的分辨率配置但守护未运行，正在自动恢复")
                    patchManager.ensureDaemonRunning(copyAsset = true)
                    Thread.sleep(450)
                    val second = patchManager.probeStatus()
                    if (second.ok) status = patchManager.parseProbe(second)
                }
                PollOutcome.Success(status)
            }
            when (outcome) {
                is PollOutcome.RootDenied -> {
                    _ui.update { it.copy(root = RootUi.NotReady(outcome.reason), rootDetected = true) }
                    if (lastRootLogKey != "denied") {
                        lastRootLogKey = "denied"
                        appendLog("Root", outcome.reason)
                    }
                }

                is PollOutcome.ProbeFailed -> {
                    rootShell.resetMode()
                    val reason = "Root 状态读取失败：${outcome.message}。请重新检测 Root 授权。"
                    _ui.update { it.copy(root = RootUi.NotReady(reason), rootDetected = true) }
                    if (lastRootLogKey != "probe_failed:${outcome.message}") {
                        lastRootLogKey = "probe_failed:${outcome.message}"
                        appendLog("Root", reason)
                    }
                }

                is PollOutcome.Success -> {
                    val mode = rootShell.mode?.label ?: "su"
                    _ui.update {
                        it.copy(
                            root = RootUi.Ready(modeLabel = mode),
                            rootDetected = true,
                            patch = outcome.status,
                            notificationsAllowed = notifier.hasPermission()
                        )
                    }
                    if (lastRootLogKey != "ready:${mode}") {
                        lastRootLogKey = "ready:${mode}"
                        appendLog("Root", "Root 已授权 · 权限通道：$mode")
                    }
                    onStatusUpdated(outcome.status)
                }
            }
        }
    }

    private sealed interface PollOutcome {
        data class Success(val status: PatchStatus) : PollOutcome
        data class RootDenied(val reason: String) : PollOutcome
        data class ProbeFailed(val message: String) : PollOutcome
    }

    /** Persists mirrored state, updates logs and keeps the optional notification fresh. */
    private fun onStatusUpdated(status: PatchStatus) {
        val persisted = store.load()
        val enabled = status.configPresent && status.matchedTarget
        if (persisted.patchEnabled != status.configPresent ||
            persisted.enabledWidth != (if (enabled) status.targetWidth else 0) ||
            persisted.enabledHeight != (if (enabled) status.targetHeight else 0)
        ) {
            store.setPatchMirror(enabled, status.targetWidth, status.targetHeight)
        }
        val key = "${status.configPresent}|${status.alive}|${status.state.wire}|${status.pid}|${status.targetWidth}x${status.targetHeight}"
        if (key != lastStatusLogKey) {
            val previous = lastStatusLogKey
            lastStatusLogKey = key
            if (previous.isNotEmpty() || status.configPresent) {
                appendLog("状态", describeStatus(status))
            }
        }
        syncNotification(status, force = false)
    }

    private fun describeStatus(status: PatchStatus): String = when {
        !status.configPresent -> "原生超清未开启"
        status.state == PatchRunState.APPLIED || status.state == PatchRunState.ALREADY ->
            "「${status.targetWidth}×${status.targetHeight}」已在 PID ${status.pid ?: "?"} 通过回读校验"
        status.state == PatchRunState.WAITING_GAME ->
            "守护已就绪，等待《星布谷地》启动 · 目标 ${status.targetWidth}×${status.targetHeight}"
        status.state == PatchRunState.NO_LIBRARY ->
            "已发现游戏进程，等待 libunity.so 加载"
        status.state == PatchRunState.MISMATCH ->
            "已拦截：当前 libunity.so 指令指纹不匹配，未写入任何内存"
        status.state == PatchRunState.WRITE_FAILED ->
            "写入或回读校验失败：${status.detail.ifBlank { "unknown" }}"
        else -> status.state.label
    }

    private fun syncNotification(status: PatchStatus, force: Boolean) {
        if (status.configPresent && status.alive && status.matchedTarget) {
            val tierTitle = _ui.value.options.firstOrNull {
                it.width == status.targetWidth && it.height == status.targetHeight
            }?.tier?.title ?: "超清"
            val key = "${status.targetWidth}x${status.targetHeight}|${status.state.wire}|${status.pid}|${status.alive}"
            if (force || key != lastNotificationKey) {
                lastNotificationKey = key
                notifier.show(status, tierTitle)
            }
        } else {
            lastNotificationKey = ""
            notifier.cancel()
        }
    }

    // ---------------------------------------------------------------------
    // User actions: select tier, enable/switch, disable, launch game
    // ---------------------------------------------------------------------

    fun setPage(page: AppPage) {
        _ui.update { it.copy(page = page) }
    }

    fun selectTier(tier: ResolutionTier) {
        val state = _ui.value
        if (state.busy) return
        val plan = state.options.firstOrNull { it.tier == tier }
        if (plan == null || !plan.available) {
            emit(plan?.unavailableReason ?: "当前档位不可用")
            return
        }
        _ui.update { it.copy(selectedTier = tier) }
        store.saveSelectedTier(tier)
    }

    /** Primary contextual button: enable / switch+launch / launch. */
    fun onPrimaryAction() {
        val state = _ui.value
        if (state.busy) return
        val plan = state.selectedPlan
        if (plan == null) {
            emit("尚未读取到平板面板分辨率，请稍后重试")
            refreshGameInfo()
            return
        }
        if (!plan.available) {
            emit(plan.unavailableReason ?: "${plan.tier.title}档不可用")
            return
        }
        // Already configured for this tier: the primary action simply launches the game.
        if (state.enabledForSelected && state.game.installed) {
            launchGame()
            return
        }
        if (state.root !is RootUi.Ready) {
            emit("原生超清需要 Root 权限，正在重新检测…")
            refreshRootStatus()
            return
        }
        if (!state.riskAccepted) {
            _ui.update { it.copy(showRiskDialog = true) }
            return
        }
        if (state.enabled && state.patch.state == PatchRunState.MISMATCH) {
            emit("当前游戏版本的指令指纹不匹配，写入已停止；请先停用原生超清并等待适配更新")
            return
        }
        if (state.patch.gameRunning) {
            _ui.update { it.copy(showRestartDialog = true, restartDialogAction = DialogAction.ENABLE) }
            return
        }
        performEnable(plan, launchAfter = state.game.installed, forceStopPackage = null)
    }

    /** Outlined secondary button: stop the watcher and restore stock behaviour. */
    fun onDisableAction() {
        val state = _ui.value
        if (state.busy) return
        if (state.root !is RootUi.Ready) {
            emit("请先重新检测并授予 Root 权限，才能停用并清理配置")
            refreshRootStatus()
            return
        }
        if (!state.enabled) {
            emit("原生超清尚未开启")
            return
        }
        if (state.patch.gameRunning) {
            _ui.update { it.copy(showRestartDialog = true, restartDialogAction = DialogAction.DISABLE) }
            return
        }
        performDisable(closeGame = false, forceStopPackage = null)
    }

    fun acceptRiskAndContinue() {
        store.setRiskAccepted(true)
        _ui.update { it.copy(riskAccepted = true, showRiskDialog = false) }
        onPrimaryAction()
    }

    fun dismissRiskDialog() {
        _ui.update { it.copy(showRiskDialog = false) }
    }

    fun confirmRestartDialog() {
        val state = _ui.value
        val action = state.restartDialogAction
        _ui.update { it.copy(showRestartDialog = false) }
        when (action) {
            DialogAction.ENABLE -> {
                val plan = state.selectedPlan ?: return
                val pkg = state.game.packageName.takeIf { state.game.installed && it.isNotBlank() }
                performEnable(plan, launchAfter = state.game.installed, forceStopPackage = pkg)
            }

            DialogAction.DISABLE -> {
                val pkg = state.game.packageName.takeIf { state.game.installed && state.patch.gameRunning && it.isNotBlank() }
                performDisable(closeGame = pkg != null, forceStopPackage = pkg)
            }
        }
    }

    fun dismissRestartDialog() {
        _ui.update { it.copy(showRestartDialog = false) }
    }

    private fun performEnable(plan: ResolutionPlan, launchAfter: Boolean, forceStopPackage: String?) {
        if (_ui.value.busy) return
        operationJob?.cancel()
        operationJob = viewModelScope.launch {
            setBusy(true, "正在写入「${plan.tier.title}」配置…")
            appendLog("引擎", "准备启用「${plan.tier.title}」· ${plan.width}×${plan.height}${if (forceStopPackage != null) " · 将重启游戏" else ""}")
            val result: EnableIo = rootMutex.withLock {
                withContext(Dispatchers.IO) {
                    val enabled = patchManager.enable(plan.width, plan.height, forceStopPackage)
                    if (!enabled.output.contains("STARBLOOM=enabled") || enabled.timedOut) {
                        return@withContext EnableIo(false, describeRootFailure(enabled), null)
                    }
                    Thread.sleep(500)
                    val probe = patchManager.probeStatus()
                    val status = if (probe.ok) patchManager.parseProbe(probe) else null
                    EnableIo(true, "", status)
                }
            }
            if (result.ok) {
                store.saveSelectedTier(plan.tier)
                val status = result.status ?: _ui.value.patch.copy(
                    configPresent = true,
                    targetWidth = plan.width,
                    targetHeight = plan.height,
                    alive = true,
                    state = PatchRunState.WAITING_GAME
                )
                _ui.update { it.copy(patch = status, selectedTier = plan.tier, root = RootUi.Ready(rootShell.mode?.label ?: "su")) }
                onStatusUpdated(status)
                setBusy(false, null)
                val installed = _ui.value.game.installed
                appendLog("引擎", "配置已写入 ${plan.width}×${plan.height}，守护进程接管；游戏需以新进程启动")
                if (launchAfter && installed) {
                    emit("已启用「${plan.tier.title}」${plan.width}×${plan.height}，正在启动《星布谷地》…")
                    launchGameInternal(_ui.value.game.packageName)
                } else if (!installed) {
                    emit("配置已写入并等待游戏；检测到《星布谷地》安装后可一键启动")
                } else {
                    emit("已启用「${plan.tier.title}」· ${plan.width}×${plan.height}")
                }
            } else {
                setBusy(false, null)
                appendLog("引擎", "启用失败：${result.message}")
                emit("启用失败：${result.message}")
                viewModelScope.launch { pollOnce(forceRoot = false) }
            }
        }
    }

    private data class EnableIo(val ok: Boolean, val message: String, val status: PatchStatus?)

    private fun performDisable(closeGame: Boolean, forceStopPackage: String?) {
        if (_ui.value.busy) return
        operationJob?.cancel()
        operationJob = viewModelScope.launch {
            setBusy(true, if (closeGame) "正在停用并关闭游戏…" else "正在停用原生超清…")
            appendLog("引擎", if (closeGame) "停用原生超清并请求关闭游戏以恢复原厂渲染" else "停用原生超清守护与配置")
            val result: DisableIo = rootMutex.withLock {
                withContext(Dispatchers.IO) {
                    val disabled = patchManager.disable(if (closeGame) forceStopPackage else null)
                    if (!disabled.output.contains("STARBLOOM=disabled") || disabled.timedOut) {
                        return@withContext DisableIo(false, describeRootFailure(disabled), null)
                    }
                    Thread.sleep(250)
                    val probe = patchManager.probeStatus()
                    val status = if (probe.ok) patchManager.parseProbe(probe) else PatchStatus()
                    DisableIo(true, "", status)
                }
            }
            if (result.ok) {
                val status = result.status ?: PatchStatus()
                store.setPatchMirror(false, 0, 0)
                notifier.cancel()
                lastNotificationKey = ""
                _ui.update { it.copy(patch = status, root = RootUi.Ready(rootShell.mode?.label ?: "su")) }
                setBusy(false, null)
                appendLog("引擎", "已停止守护并删除分辨率配置；已打入当前进程的内存修改会随该进程退出而消失")
                emit(
                    if (closeGame) "已停用原生超清并关闭游戏；下次启动恢复原厂渲染"
                    else "已停用原生超清；重启游戏后恢复原厂渲染"
                )
                lastStatusLogKey = ""
                onStatusUpdated(status)
            } else {
                setBusy(false, null)
                appendLog("引擎", "停用失败：${result.message}")
                emit("停用失败：${result.message}")
                viewModelScope.launch { pollOnce(forceRoot = false) }
            }
        }
    }

    private data class DisableIo(val ok: Boolean, val message: String, val status: PatchStatus?)

    fun launchGame() {
        val game = _ui.value.game
        if (!game.installed || game.packageName.isBlank()) {
            emit("未检测到《星布谷地》，请先安装游戏")
            return
        }
        viewModelScope.launch { launchGameInternal(game.packageName) }
    }

    private fun launchGameInternal(packageName: String) {
        val intent = app.packageManager.getLaunchIntentForPackage(packageName)
        if (intent == null) {
            appendLog("游戏", "未能获取 $packageName 的启动入口")
            emit("未能找到游戏启动入口，请从桌面启动")
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            app.startActivity(intent)
            appendLog("游戏", "已请求启动《星布谷地》($packageName)")
        } catch (t: Throwable) {
            appendLog("游戏", "启动失败：${t.message ?: t.javaClass.simpleName}")
            emit("启动游戏失败：${t.message ?: "未知错误"}")
        }
    }

    // ---------------------------------------------------------------------
    // Official tuning checklist, notifications, diagnostics
    // ---------------------------------------------------------------------

    fun toggleTuneTip(id: String) {
        if (TuneGuide.tips.none { it.id == id }) return
        val current = _ui.value.checkedTuneIds
        val next = if (id in current) current - id else current + id
        store.setTuneChecked(next)
        _ui.update { it.copy(checkedTuneIds = next) }
    }

    fun resetTuneProgress() {
        store.setTuneChecked(emptySet())
        _ui.update { it.copy(checkedTuneIds = emptySet()) }
    }

    fun onNotificationPermissionResult() {
        val allowed = notifier.hasPermission()
        _ui.update { it.copy(notificationsAllowed = allowed) }
        val status = _ui.value.patch
        syncNotification(status, force = allowed)
    }

    fun clearLogs() {
        lastStatusLogKey = ""
        lastRootLogKey = ""
        _ui.update { it.copy(logs = listOf(LogEntry(nowLabel(), "系统", "运行记录已清空"))) }
    }

    private fun refreshGameInfo() {
        val game = loadGameInfo()
        _ui.update { it.copy(game = game) }
    }

    private fun loadGameInfo(): GameInfo {
        val pm = app.packageManager
        val installed = PatchManager.SUPPORTED_PACKAGES.filter { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }
        val chosen = installed.firstOrNull { it == PatchManager.PREFERRED_PACKAGE } ?: installed.firstOrNull()
            ?: return GameInfo(installed = false)
        return try {
            val info = pm.getPackageInfo(chosen, 0)
            val icon = runCatching {
                pm.getApplicationIcon(chosen)
                    .toBitmap(128, 128, Bitmap.Config.ARGB_8888)
                    .asImageBitmap()
            }.getOrNull()
            val label = runCatching {
                info.applicationInfo?.let { pm.getApplicationLabel(it).toString() }
            }.getOrNull() ?: "星布谷地"
            GameInfo(
                installed = true,
                packageName = chosen,
                versionName = info.versionName,
                displayName = label.ifBlank { "星布谷地" },
                icon = icon
            )
        } catch (_: Throwable) {
            GameInfo(installed = false)
        }
    }

    private fun detectPanelLandscape(): Pair<Int?, Int?> {
        val mode = runCatching {
            val dm = app.getSystemService(DisplayManager::class.java)
            dm?.getDisplay(Display.DEFAULT_DISPLAY)?.mode
        }.getOrNull()
        if (mode != null && mode.physicalWidth > 0 && mode.physicalHeight > 0) {
            val (w, h) = ResolutionPlanner.landscape(mode.physicalWidth, mode.physicalHeight)
            return w to h
        }
        val dm = app.resources.displayMetrics
        if (dm.widthPixels > 0 && dm.heightPixels > 0) {
            val (w, h) = ResolutionPlanner.landscape(dm.widthPixels, dm.heightPixels)
            return w to h
        }
        return null to null
    }

    private fun describeRootFailure(result: RootResult): String {
        if (result.timedOut) return "Root 命令超时，请检查超级用户授权"
        val text = (result.error + "\n" + result.output).trim().lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() && it != "STARBLOOM=enabled" && it != "STARBLOOM=disabled" }
            ?: "退出码 ${result.code}"
        return text.take(180)
    }

    private fun setBusy(busy: Boolean, label: String?) {
        _ui.update { it.copy(busy = busy, busyLabel = if (busy) label else null) }
    }

    private fun appendLog(channel: String, message: String) {
        val entry = LogEntry(nowLabel(), channel, message.replace('\n', ' ').take(MAX_LOG_MESSAGE))
        _ui.update { it.copy(logs = (listOf(entry) + it.logs).take(MAX_LOGS)) }
    }

    private fun nowLabel(): String = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

    private fun emit(text: String) {
        _events.tryEmit(UiEvent.Message(text))
    }

    override fun onCleared() {
        pollingJob?.cancel()
        operationJob?.cancel()
        super.onCleared()
    }

    companion object {
        private const val POLL_INTERVAL_MS = 1600L
        private const val MAX_LOGS = 120
        private const val MAX_LOG_MESSAGE = 340
    }
}
