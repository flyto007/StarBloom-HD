package com.starbloom.hd.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.starbloom.hd.core.PatchFingerprint
import com.starbloom.hd.core.PatchRunState
import com.starbloom.hd.core.PatchStatus
import com.starbloom.hd.core.ResolutionPlan
import com.starbloom.hd.core.ResolutionTier
import com.starbloom.hd.ui.RootUi
import com.starbloom.hd.ui.UiState
import com.starbloom.hd.ui.theme.GlassPanel
import com.starbloom.hd.ui.theme.OutlineActionButton
import com.starbloom.hd.ui.theme.PillChip
import com.starbloom.hd.ui.theme.PrimaryGradientButton
import com.starbloom.hd.ui.theme.SB
import com.starbloom.hd.ui.theme.SBType
import com.starbloom.hd.ui.theme.ScreenTitle

@Composable
fun BoostScreen(
    state: UiState,
    onSelectTier: (ResolutionTier) -> Unit,
    onPrimary: () -> Unit,
    onDisable: () -> Unit,
    onRefreshRoot: () -> Unit,
    onNavigateSafety: () -> Unit,
    onRequestNotifications: () -> Unit
) {
    val scroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 32.dp, vertical = 20.dp)
    ) {
        ScreenTitle(
            overline = "StarBloom HD · Tablet Engine",
            title = "原生超清",
            subtitle = "让《星布谷地》按平板面板的原生像素渲染，而不是把低分辨率画面放大铺满。",
            trailing = {
                RootStatusChip(state.root)
            }
        )
        Spacer(Modifier.height(12.dp))
        RiskBanner(onNavigateSafety)
        Spacer(Modifier.height(14.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val twoColumns = maxWidth >= 760.dp
            if (twoColumns) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1.18f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        HeroCard(state)
                        TierSelector(state, onSelectTier)
                        ActionArea(state, onPrimary, onDisable)
                    }
                    Column(modifier = Modifier.weight(0.82f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        TelemetryCard(state, onRefreshRoot, onRequestNotifications)
                        FlowCard()
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    HeroCard(state)
                    TelemetryCard(state, onRefreshRoot, onRequestNotifications)
                    TierSelector(state, onSelectTier)
                    ActionArea(state, onPrimary, onDisable)
                    FlowCard()
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "星绘超清是非官方画质工具，与米哈游无关。原生超清为需要 Root 的实验性实现，请先阅读安全说明。",
            style = SBType.Small,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun RootStatusChip(root: RootUi) {
    when (root) {
        RootUi.Checking -> PillChip("正在检测 Root", SB.Sky, leadingDot = true)
        is RootUi.Ready -> PillChip("Root 已授权", SB.Mint, leadingDot = true)
        is RootUi.NotReady -> PillChip("Root 未授权", SB.Amber, leadingDot = true)
    }
}

@Composable
private fun RiskBanner(onDetails: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SB.Amber.copy(alpha = 0.095f))
            .border(1.dp, SB.Amber.copy(alpha = 0.26f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = SB.Amber, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(9.dp))
        Text(
            text = "实验性原生超清 · 需 Root · 存在账号与稳定性风险，建议先读说明或使用官方精调",
            color = Color(0xFFFFD8A0),
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "查看说明",
            color = SB.Amber,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onDetails)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun HeroCard(state: UiState) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF163D55), Color(0xFF102B46), Color(0xFF121C3D)),
                    start = Offset(0f, 0f),
                    end = Offset(1200f, 700f)
                )
            )
            .border(1.dp, Brush.linearGradient(listOf(SB.Mint.copy(alpha = 0.42f), Color.White.copy(alpha = 0.07f), SB.Sky.copy(alpha = 0.20f))), shape)
    ) {
        // Decorative orbit rings, kept behind text.
        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
            val c = Offset(size.width * 0.91f, size.height * 0.12f)
            drawCircle(color = SB.Mint.copy(alpha = 0.10f), radius = size.width * 0.33f, center = c, style = Stroke(width = 1.3f))
            drawCircle(color = SB.Sky.copy(alpha = 0.09f), radius = size.width * 0.48f, center = c, style = Stroke(width = 1.0f))
            drawCircle(color = SB.Cream.copy(alpha = 0.26f), radius = 2.4f, center = Offset(size.width * 0.81f, size.height * 0.25f))
            drawCircle(color = SB.Mint.copy(alpha = 0.25f), radius = 1.6f, center = Offset(size.width * 0.93f, size.height * 0.42f))
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GameArtwork(state)
                Spacer(Modifier.width(15.dp))
                Column(Modifier.weight(1f)) {
                    Text("PETIT PLANET · TABLET HD", style = SBType.Overline, fontSize = 10.sp, letterSpacing = 1.4.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(state.game.displayName, fontSize = 25.sp, fontWeight = FontWeight.Bold, color = SB.TextPrimary, letterSpacing = 0.3.sp)
                    Spacer(Modifier.height(4.dp))
                    val installedLine = if (state.game.installed) {
                        buildString {
                            append("已检测到客户端")
                            state.game.versionName?.let { append(" · v$it") }
                            if (state.patch.gameRunning) append(" · 运行中 PID ${state.patch.pid ?: "?"}")
                        }
                    } else {
                        "未检测到客户端 · 支持国服 / B站服 / 国际服"
                    }
                    Text(
                        text = installedLine,
                        fontSize = 12.sp,
                        color = if (state.game.installed) SB.MintSoft.copy(alpha = 0.9f) else SB.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                HeroStatusBadge(state)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "让星布谷地按平板的原生像素来渲染。",
                fontSize = 22.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.Bold,
                color = SB.Cream,
                letterSpacing = 0.2.sp
            )
            Spacer(Modifier.height(11.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                HeroTag("仅改渲染分辨率")
                HeroTag("三重指令指纹")
                HeroTag("停用即恢复")
            }
        }
    }
}

@Composable
private fun HeroTag(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SB.Mint.copy(alpha = 0.9f), modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, color = SB.TextSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun GameArtwork(state: UiState) {
    val shape = RoundedCornerShape(17.dp)
    Box(
        modifier = Modifier
            .size(62.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF234C67), Color(0xFF142944))))
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (state.game.icon != null) {
            Image(
                bitmap = state.game.icon,
                contentDescription = "星布谷地图标",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().padding(3.dp).clip(RoundedCornerShape(14.dp))
            )
        } else {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = SB.Mint, modifier = Modifier.size(32.dp))
        }
    }
}

@Composable
private fun HeroStatusBadge(state: UiState) {
    val status = state.patch
    val (label, color) = when {
        !status.configPresent -> "原生超清未开启" to SB.TextSecondary
        !status.alive -> "守护未运行" to SB.Amber
        status.state == PatchRunState.MISMATCH -> "版本不匹配 · 已拦截" to SB.Amber
        status.state == PatchRunState.WRITE_FAILED -> "写入校验失败" to SB.Coral
        status.state == PatchRunState.APPLIED || status.state == PatchRunState.ALREADY -> "原生超清生效中" to SB.Mint
        status.configPresent -> "守护中" to SB.Sky
        else -> "原生超清未开启" to SB.TextSecondary
    }
    PillChip(text = label, color = color, leadingDot = true, fontSize = 11, modifier = Modifier.widthIn(max = 164.dp))
}

@Composable
private fun TierSelector(state: UiState, onSelect: (ResolutionTier) -> Unit) {
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(17.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("选择渲染档位", style = SBType.CardTitle)
                Spacer(Modifier.height(3.dp))
                Text("根据你的平板面板自动换算目标像素，保持横屏比例和偶数宽高。", style = SBType.Small)
            }
            PillChip("已选 ${state.selectedTier.title}", SB.Mint, fontSize = 11)
        }
        Spacer(Modifier.height(11.dp))
        val plans = state.options
        if (plans.isEmpty()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.035f)),
                contentAlignment = Alignment.Center
            ) {
                Text("正在读取平板面板分辨率…", color = SB.TextMuted, fontSize = 13.sp)
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                for (tier in ResolutionTier.entries) {
                    val plan = plans.firstOrNull { it.tier == tier }
                    TierCard(
                        plan = plan,
                        selected = state.selectedTier == tier,
                        busy = state.busy,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelect(tier) }
                    )
                }
            }
            val selectedPlan = state.selectedPlan
            val note = when {
                selectedPlan == null -> null
                !selectedPlan.available -> selectedPlan.unavailableReason
                selectedPlan.available && selectedPlan.unavailableReason != null -> selectedPlan.unavailableReason
                state.selectedTier == ResolutionTier.SUPERSAMPLE -> "超采样档的 GPU 负载最高；如果掉帧或发热，请降回「原生」或「均衡」。"
                state.selectedTier == ResolutionTier.BALANCED -> "均衡档约使用面板 56% 的像素；适合长时间游玩或中端芯片。"
                else -> "原生档不会超过面板像素；超过 4K 像素预算的大屏平板会自动等比例收敛。"
            }
            if (note != null) {
                Spacer(Modifier.height(11.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = SB.TextMuted, modifier = Modifier.padding(top = 1.dp).size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(note, style = SBType.Small, lineHeight = 17.sp, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TierCard(
    plan: ResolutionPlan?,
    selected: Boolean,
    busy: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val available = plan?.available == true
    val shape = RoundedCornerShape(20.dp)
    val accent = when (plan?.tier) {
        ResolutionTier.BALANCED -> SB.Sky
        ResolutionTier.NATIVE -> SB.Mint
        ResolutionTier.SUPERSAMPLE -> SB.Gold
        null -> SB.TextMuted
    }
    val borderColor = when {
        selected -> accent.copy(alpha = 0.88f)
        available -> Color.White.copy(alpha = 0.085f)
        else -> Color.White.copy(alpha = 0.05f)
    }
    val background = if (selected) {
        Brush.linearGradient(listOf(accent.copy(alpha = 0.21f), accent.copy(alpha = 0.06f), Color(0xFF0D2035)))
    } else {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = if (available) 0.055f else 0.025f), Color.White.copy(alpha = 0.022f)))
    }
    Column(
        modifier = modifier
            .height(164.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .clickable(enabled = !busy && plan != null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp)
    ) {
        if (plan == null) {
            Text("—", color = SB.TextMuted)
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = plan.tier.title,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = if (available) SB.TextPrimary else SB.TextMuted,
                maxLines = 1
            )
            if (selected) {
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Rounded.CheckCircle, contentDescription = "已选中", tint = accent, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(accent.copy(alpha = if (available) 0.16f else 0.07f))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    plan.tier.ratioLabel,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    color = if (available) accent else SB.TextMuted
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (available) {
            Text(
                text = "${plan.width} × ${plan.height}",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) SB.TextPrimary else SB.TextPrimary.copy(alpha = 0.9f),
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = plan.tier.tagline,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = SB.TextSecondary.copy(alpha = 0.82f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.16f))
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "${plan.pixelFractionPercent}% 面板像素",
                    color = if (selected) accent else SB.TextSecondary,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = SB.Amber.copy(alpha = 0.8f), modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text("当前面板不可用", color = SB.Amber.copy(alpha = 0.9f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = "1.25× 目标约为 ${plan.width} × ${plan.height}，超出安全像素预算。",
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = SB.TextMuted
            )
            Spacer(Modifier.weight(1f))
            Text("建议使用「原生」档", fontSize = 10.5.sp, color = SB.TextMuted)
        }
    }
}

@Composable
private fun ActionArea(state: UiState, onPrimary: () -> Unit, onDisable: () -> Unit) {
    val plan = state.selectedPlan
    val blockedByMismatch = state.enabled && state.patch.state == PatchRunState.MISMATCH
    val primaryText = when {
        state.busy -> state.busyLabel ?: "处理中…"
        blockedByMismatch -> "当前版本未适配 · 已安全拦截"
        state.enabledForSelected && state.game.installed -> if (state.patch.gameRunning) "返回星布谷地" else "启动星布谷地"
        state.enabledForSelected -> "更新原生超清配置"
        state.enabled && plan != null -> "切换到「${plan.tier.title}」${if (state.game.installed) "并启动" else ""}"
        plan != null -> "开启「${plan.tier.title}」${if (state.game.installed) "并启动游戏" else " · 等待游戏"}"
        else -> "正在读取显示面板…"
    }
    val primaryEnabled = !state.busy && plan?.available == true && !blockedByMismatch
    val actionButton: @Composable (Modifier) -> Unit = { modifier ->
        PrimaryGradientButton(
            text = primaryText,
            onClick = onPrimary,
            enabled = primaryEnabled,
            leadingIcon = when {
                state.enabledForSelected && state.game.installed -> Icons.Rounded.PlayArrow
                else -> Icons.Rounded.AutoAwesome
            },
            trailingIcon = if (state.enabledForSelected && state.game.installed) null else Icons.Rounded.PlayArrow.takeIf { state.game.installed },
            modifier = modifier.height(60.dp)
        )
    }
    Column(Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val narrow = maxWidth < 430.dp
            if (state.enabled) {
                if (narrow) {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        actionButton(Modifier.fillMaxWidth())
                        OutlineActionButton(
                            text = "停用并恢复原厂",
                            onClick = onDisable,
                            leadingIcon = Icons.Rounded.Restore,
                            enabled = !state.busy,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            height = 52.dp
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        actionButton(Modifier.weight(1f))
                        OutlineActionButton(
                            text = "停用并恢复原厂",
                            onClick = onDisable,
                            leadingIcon = Icons.Rounded.Restore,
                            enabled = !state.busy,
                            modifier = Modifier.height(60.dp),
                            height = 60.dp
                        )
                    }
                }
            } else {
                actionButton(Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(12.dp))
        HelperNote(state)
    }
}

@Composable
private fun HelperNote(state: UiState) {
    val status = state.patch
    val (text, color, icon) = when {
        state.busy -> Triple(state.busyLabel ?: "正在处理…", SB.Sky, Icons.Rounded.Info)
        state.root is RootUi.Checking -> Triple("正在检测 Root 权限，稍候即可开启原生超清。", SB.TextMuted, Icons.Rounded.Info)
        state.root is RootUi.NotReady && !state.enabled ->
            Triple("尚未获得 Root。没有 Root？右侧的「官方精调」无需权限，也能明显改善清晰度。", SB.Amber, Icons.Rounded.Info)
        status.state == PatchRunState.MISMATCH ->
            Triple("当前游戏版本的 libunity.so 与已验证指纹不一致，引擎已安全停止写入。请等待适配更新，切勿强行关闭校验。", SB.Amber, Icons.Rounded.WarningAmber)
        status.state == PatchRunState.WRITE_FAILED ->
            Triple("写入或回读校验失败，请先停用并完全重启游戏；详细输出见「安全与设置」的运行记录。", SB.Coral, Icons.Rounded.WarningAmber)
        status.state == PatchRunState.APPLIED || status.state == PatchRunState.ALREADY ->
            Triple("已通过完整回读校验（84 字节）。回到游戏若没有变化，请完全退出游戏后再从本页启动。", SB.MintSoft, Icons.Rounded.CheckCircle)
        state.enabledForSelected ->
            Triple("配置已就绪。点按上方按钮启动游戏，守护进程约 1 秒内校验并写入；回到本页可看 PID 与结果。", SB.TextSecondary, Icons.Rounded.Info)
        state.enabled && !state.enabledForSelected ->
            Triple("当前生效中的配置为 ${status.targetWidth}×${status.targetHeight}。切换新档位需要重写配置并重启游戏。", SB.Sky, Icons.Rounded.Info)
        else -> Triple("开启后会自动关闭正在运行的游戏并以新分辨率重新启动；未 Root 的设备请改用「官方精调」。", SB.TextSecondary, Icons.Rounded.Info)
    }
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = color.copy(alpha = 0.9f), modifier = Modifier.padding(top = 2.dp).size(15.dp))
        Spacer(Modifier.width(7.dp))
        Text(text = text, color = color, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun TelemetryCard(state: UiState, onRefreshRoot: () -> Unit, onRequestNotifications: () -> Unit) {
    val status = state.patch
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(SB.Mint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Memory, contentDescription = null, tint = SB.Mint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("引擎遥测", style = SBType.CardTitle, fontSize = 17.sp)
                Text("实时读取守护进程、游戏 PID 与内存校验结果", style = SBType.Small, fontSize = 11.5.sp)
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.055f))
                    .clickable(enabled = !state.busy, onClick = onRefreshRoot),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "重新检测 Root", tint = SB.TextSecondary, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        val panelText = if (state.nativePanelWidth != null && state.nativePanelHeight != null) {
            "${state.nativePanelWidth} × ${state.nativePanelHeight}"
        } else {
            "读取中…"
        }
        TelemetryRow(
            label = "Root 权限",
            value = when (val root = state.root) {
                RootUi.Checking -> "检测中…"
                is RootUi.Ready -> "已授权 · ${root.modeLabel}"
                is RootUi.NotReady -> "未授权"
            },
            valueColor = when (state.root) {
                is RootUi.Ready -> SB.Mint
                is RootUi.NotReady -> SB.Amber
                else -> SB.Sky
            }
        )
        TelemetryDivider()
        TelemetryRow("平板物理面板", "$panelText · 横屏")
        TelemetryDivider()
        TelemetryRow(
            label = "渲染目标",
            value = if (status.configPresent && status.matchedTarget) {
                "${status.targetWidth} × ${status.targetHeight}${if (state.enabledForSelected) "" else "（当前生效）"}"
            } else {
                state.selectedPlan?.let { "待应用 · ${it.width} × ${it.height}" } ?: "—"
            },
            valueColor = if (status.configPresent) SB.MintSoft else SB.TextSecondary
        )
        TelemetryDivider()
        TelemetryRow(
            label = "守护进程",
            value = when {
                !status.configPresent -> "未开启"
                status.alive -> "运行中 · 每秒巡检"
                else -> "未运行 · 正在尝试恢复"
            },
            valueColor = when {
                !status.configPresent -> SB.TextMuted
                status.alive -> SB.Mint
                else -> SB.Amber
            }
        )
        TelemetryDivider()
        TelemetryRow(
            label = "游戏进程",
            value = when {
                status.gameRunning -> "运行中 · PID ${status.pid ?: "?"}"
                state.game.installed -> "未运行"
                else -> "未安装"
            },
            valueColor = when {
                status.gameRunning -> SB.Mint
                state.game.installed -> SB.TextSecondary
                else -> SB.Amber
            }
        )
        Spacer(Modifier.height(14.dp))
        PatchStatePanel(state)
        Spacer(Modifier.height(13.dp))
        Text("三重原始指令指纹", style = SBType.Small, fontSize = 11.sp, color = SB.TextMuted)
        Spacer(Modifier.height(7.dp))
        val guardColor = when (status.state) {
            PatchRunState.APPLIED, PatchRunState.ALREADY -> SB.Mint
            PatchRunState.MISMATCH -> SB.Amber
            else -> SB.TextMuted
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GuardChip("A", PatchFingerprint.guardHex(PatchFingerprint.OFFSET_GUARD_A), guardColor, Modifier.weight(1f))
            GuardChip("B", PatchFingerprint.guardHex(PatchFingerprint.OFFSET_GUARD_B), guardColor, Modifier.weight(1f))
            GuardChip("C", PatchFingerprint.guardHex(PatchFingerprint.OFFSET_GUARD_C), guardColor, Modifier.weight(1f))
        }
        if (status.configPresent && !state.notificationsAllowed) {
            Spacer(Modifier.height(11.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.045f))
                    .clickable(onClick = onRequestNotifications)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = SB.Sky, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(7.dp))
                Text("允许通知，游戏途中也能查看守护状态", color = SB.SkySoft, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TelemetryRow(label: String, value: String, valueColor: Color = SB.TextPrimary) {
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = SB.TextMuted, fontSize = 12.5.sp)
        Spacer(Modifier.width(10.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TelemetryDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.055f)))
}

private data class StateVisual(
    val color: Color,
    val label: String,
    val detail: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@Composable
private fun PatchStatePanel(state: UiState) {
    val status = state.patch
    val visual = buildStateVisual(state)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(visual.color.copy(alpha = 0.085f))
            .border(1.dp, visual.color.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(visual.icon, contentDescription = null, tint = visual.color, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = visual.label,
                color = visual.color,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (status.configPresent) {
                val mono = FontFamily.Monospace
                Text(
                    text = "${status.targetWidth}×${status.targetHeight}",
                    color = visual.color.copy(alpha = 0.9f),
                    fontFamily = mono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(visual.detail, color = SB.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
        if (status.libunityBase != null && (status.state == PatchRunState.APPLIED || status.state == PatchRunState.MISMATCH || status.state == PatchRunState.ALREADY)) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "libunity 基址 ${status.libunityBase}",
                color = SB.TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.5.sp,
                maxLines = 1
            )
        }
    }
}

private fun buildStateVisual(state: UiState): StateVisual {
    val status = state.patch
    return when {
        !status.configPresent -> StateVisual(
            color = SB.TextMuted,
            label = "原生超清未开启",
            detail = "当前使用游戏自身的渲染设置。选择档位并开启后，守护进程会自动识别游戏并应用平板原生分辨率。",
            icon = Icons.Rounded.Shield
        )
        !status.alive -> StateVisual(
            color = SB.Amber,
            label = "守护进程未运行",
            detail = "分辨率配置仍在，但后台守护未运行。应用正在尝试自动恢复；若持续失败，请重新检测 Root。",
            icon = Icons.Rounded.WarningAmber
        )
        status.state == PatchRunState.MISMATCH -> StateVisual(
            color = SB.Amber,
            label = "已安全拦截 · 版本指纹不匹配",
            detail = "三处原始指令字没有全部匹配，未向游戏内存写入任何字节。通常是游戏更新了 libunity.so；请停用并等待适配更新。",
            icon = Icons.Rounded.Shield
        )
        status.state == PatchRunState.WRITE_FAILED -> StateVisual(
            color = SB.Coral,
            label = "写入或回读校验失败",
            detail = "守护未报告生效（${status.detail.ifBlank { "unknown" }}）。请停用并完全重启游戏，再查看「安全与设置」中的运行记录。",
            icon = Icons.Rounded.WarningAmber
        )
        status.state == PatchRunState.APPLIED || status.state == PatchRunState.ALREADY -> StateVisual(
            color = SB.Mint,
            label = "已生效 · 内存回读校验通过",
            detail = "PID ${status.pid ?: "?"} 的渲染目标已指向 ${status.targetWidth}×${status.targetHeight}。代码洞与分支指令共 84 字节已回读一致；如果刚进游戏，请稍等 1–3 秒。",
            icon = Icons.Rounded.CheckCircle
        )
        status.state == PatchRunState.WAITING_GAME || status.state == PatchRunState.NO_LIBRARY -> StateVisual(
            color = SB.Sky,
            label = if (status.gameRunning) "等待 libunity.so 加载" else "守护中 · 等待游戏启动",
            detail = if (status.gameRunning) "已发现游戏进程，原生库映射后会立刻校验指纹、写入并回读校验。"
            else "分辨率配置已写入。启动《星布谷地》后，守护进程会在约 1 秒内按 ${status.targetWidth}×${status.targetHeight} 自动应用。",
            icon = Icons.Rounded.AutoAwesome
        )
        else -> StateVisual(SB.TextSecondary, status.state.label, "等待守护进程上报下一次状态。", Icons.Rounded.Info)
    }
}

@Composable
private fun GuardChip(letter: String, hex: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, Color.White.copy(alpha = 0.055f), RoundedCornerShape(9.dp))
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(letter, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(4.dp))
        Text(hex, color = color.copy(alpha = 0.86f), fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, maxLines = 1)
    }
}

@Composable
private fun FlowCard() {
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        background = Brush.linearGradient(listOf(Color(0xD911253D), Color(0xD90A1A2B)))
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = SB.Gold, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text("生效流程", style = SBType.CardTitle, fontSize = 16.sp)
        }
        Spacer(Modifier.height(13.dp))
        FlowStep("1", "开启并启动", "点按主按钮。若游戏正在运行，会先关闭旧进程，再按新分辨率启动。")
        FlowStep("2", "守护自动写入", "每秒巡检游戏进程；校验三处原始指令字后才写入，并逐字节回读验证。")
        FlowStep("3", "回到本页验收", "游戏运行时遥测会显示 PID 与「已生效」。随后回到游戏，观察远景、草木与文字边缘。")
        Spacer(Modifier.height(5.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(11.dp))
                .background(SB.Sky.copy(alpha = 0.08f))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(Icons.Rounded.Info, contentDescription = null, tint = SB.Sky, modifier = Modifier.padding(top = 1.dp).size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "若遥测显示「版本指纹不匹配」，说明当前游戏客户端与已公开验证的 1.0.0 指令不一致；软件会拒绝写入，不会造成内存损坏。",
                color = SB.SkySoft.copy(alpha = 0.9f),
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FlowStep(number: String, title: String, body: String) {
    Row(modifier = Modifier.padding(bottom = 11.dp), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(23.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(SB.Mint.copy(alpha = 0.9f), SB.Sky.copy(alpha = 0.9f)))),
            contentAlignment = Alignment.Center
        ) {
            Text(number, color = SB.Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = SB.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(body, color = SB.TextSecondary.copy(alpha = 0.86f), fontSize = 12.sp, lineHeight = 18.sp)
        }
    }
}
