package com.starbloom.hd.ui

import androidx.compose.ui.graphics.ImageBitmap
import com.starbloom.hd.core.PatchRunState
import com.starbloom.hd.core.PatchStatus
import com.starbloom.hd.core.ResolutionPlan
import com.starbloom.hd.core.ResolutionPlanner
import com.starbloom.hd.core.ResolutionTier

enum class AppPage(val title: String, val subtitle: String) {
    BOOST("原生超清", "让星布谷地按平板的分辨率来渲染"),
    TUNE("官方精调", "零权限就能做的清晰度优化"),
    SAFETY("安全与设置", "原理、风险、授权与诊断")
}

sealed interface RootUi {
    data object Checking : RootUi
    data class NotReady(val message: String) : RootUi
    data class Ready(val modeLabel: String) : RootUi

    val isReady: Boolean get() = this is Ready
}

enum class DialogAction { ENABLE, DISABLE }

data class GameInfo(
    val installed: Boolean = false,
    val packageName: String = "",
    val versionName: String? = null,
    val displayName: String = "星布谷地",
    val icon: ImageBitmap? = null
)

data class LogEntry(
    val time: String,
    val channel: String,
    val message: String
)

data class TuneTip(
    val id: String,
    val title: String,
    val recommended: String,
    val why: String,
    val note: String? = null
)

object TuneGuide {
    val tips: List<TuneTip> = listOf(
        TuneTip(
            id = "quality",
            title = "画质预设",
            recommended = "高",
            why = "先把整体规格拉到最高档，再按芯片与散热情况逐项取舍，避免默认低画质让整个画面发灰、发糊。"
        ),
        TuneTip(
            id = "render_precision",
            title = "渲染精度",
            recommended = "高",
            why = "这是官方设置里最直接影响 3D 内部清晰度的选项。保持「高」，卡顿时优先下调阴影或特效，而不是渲染精度。"
        ),
        TuneTip(
            id = "anti_alias",
            title = "抗锯齿",
            recommended = "SMAA / TAA 实机对比",
            why = "SMAA 通常边缘更利落，TAA 更平滑稳定。两者没有绝对优劣，建议在同一场景来回切换，选择你更喜欢的观感。",
            note = "社区对 SMAA 与 TAA 的清晰度有争议，请以自己屏幕上的实际效果为准。"
        ),
        TuneTip(
            id = "sharpness",
            title = "锐度",
            recommended = "50 – 65",
            why = "适度锐化可以让角色轮廓、草木与文字更清晰。过高会产生白边、噪点或闪烁，不建议长时间拉满。"
        ),
        TuneTip(
            id = "textures",
            title = "纹理质量",
            recommended = "高",
            why = "显存与存储充足时保持高档，材质、贴图与 UI 细节会更扎实；它是观感清晰度的重要来源。"
        ),
        TuneTip(
            id = "effects",
            title = "阴影 / 特效 / 着色器",
            recommended = "中，必要时逐项降低",
            why = "这些选项主要影响光效与立体感，对分辨率本身影响较小。发热或掉帧时，先降它们可以保住渲染精度。"
        ),
        TuneTip(
            id = "crowd",
            title = "同屏人数",
            recommended = "星球 5 · 星空街 5–10",
            why = "减少同屏角色数量可以显著减轻 CPU 与 GPU 负担，在拥挤场景更稳帧，也便于把性能预算留给渲染精度。"
        ),
        TuneTip(
            id = "thermal",
            title = "散热与供电",
            recommended = "性能模式 + 保持通风",
            why = "关闭省电模式，避免边充边玩或戴厚重保护壳。平板一旦过热降频，再高的画质也会掉帧；可搭配平板支架或散热背夹。"
        )
    )
}

data class UiState(
    val page: AppPage = AppPage.BOOST,
    val root: RootUi = RootUi.Checking,
    val patch: PatchStatus = PatchStatus(),
    val rootDetected: Boolean = false,
    val selectedTier: ResolutionTier = ResolutionTier.NATIVE,
    val nativePanelWidth: Int? = null,
    val nativePanelHeight: Int? = null,
    val game: GameInfo = GameInfo(),
    val riskAccepted: Boolean = false,
    val showRiskDialog: Boolean = false,
    val showRestartDialog: Boolean = false,
    val restartDialogAction: DialogAction = DialogAction.ENABLE,
    val busy: Boolean = false,
    val busyLabel: String? = null,
    val notificationsAllowed: Boolean = true,
    val logs: List<LogEntry> = emptyList(),
    val checkedTuneIds: Set<String> = emptySet()
) {
    val options: List<ResolutionPlan>
        get() {
            val w = nativePanelWidth
            val h = nativePanelHeight
            return if (w != null && h != null && w > 0 && h > 0) {
                ResolutionPlanner.optionsFor(w, h)
            } else {
                emptyList()
            }
        }

    val selectedPlan: ResolutionPlan?
        get() = options.firstOrNull { it.tier == selectedTier }

    /** True when the watcher holds a config for the currently selected target. */
    val enabledForSelected: Boolean
        get() {
            val plan = selectedPlan ?: return false
            return patch.configPresent && patch.targetWidth == plan.width && patch.targetHeight == plan.height
        }

    /** Basics are enabled at all. */
    val enabled: Boolean get() = patch.configPresent

    /** Human-facing state label for the current target. */
    val liveStateLabel: String
        get() = when {
            !patch.configPresent -> "未开启"
            !patch.alive -> "守护未运行 · 正在尝试恢复"
            patch.state == PatchRunState.APPLIED || patch.state == PatchRunState.ALREADY ->
                "已生效 · 第 ${patch.pid ?: "?"} 号游戏进程"
            patch.gameRunning -> patch.state.label
            else -> "守护中 · 等待游戏启动"
        }

    val activeOnGamePid: Boolean
        get() = patch.gameRunning && patch.pid != null &&
            (patch.state == PatchRunState.APPLIED || patch.state == PatchRunState.ALREADY)

    val tuneProgress: Float
        get() = if (TuneGuide.tips.isEmpty()) 0f else checkedTuneIds.size.toFloat() / TuneGuide.tips.size.toFloat()
}

sealed interface UiEvent {
    data class Message(val text: String) : UiEvent
}
