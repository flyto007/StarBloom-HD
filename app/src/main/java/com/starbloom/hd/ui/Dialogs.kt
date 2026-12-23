package com.starbloom.hd.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.starbloom.hd.ui.theme.OutlineActionButton
import com.starbloom.hd.ui.theme.PrimaryGradientButton
import com.starbloom.hd.ui.theme.SB
import com.starbloom.hd.ui.theme.SBType

@Composable
private fun DialogSurface(
    modifier: Modifier = Modifier,
    borderColor: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF183149), Color(0xFF0D1D31), Color(0xFF0A1626))))
            .border(1.dp, borderColor, RoundedCornerShape(28.dp))
            .padding(26.dp),
        content = content
    )
}

@Composable
fun RiskConsentDialog(
    onDismiss: () -> Unit,
    onAccept: () -> Unit
) {
    var checked by remember { mutableStateOf(false) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            DialogSurface(modifier = Modifier.widthIn(max = 640.dp), borderColor = SB.Amber.copy(alpha = 0.34f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(SB.Amber.copy(alpha = 0.15f))
                            .border(1.dp, SB.Amber.copy(alpha = 0.28f), RoundedCornerShape(15.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = SB.Amber, modifier = Modifier.size(25.dp))
                    }
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f)) {
                        Text("启用前，请确认你理解这些风险", color = SB.TextPrimary, fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(3.dp))
                        Text("原生超清 · 实验性 Root 功能 · 仅修改游戏渲染分辨率", style = SBType.Small, fontSize = 12.sp, color = SB.Amber.copy(alpha = 0.88f))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Column {
                    RiskConsentItem(Icons.Rounded.Shield, "需要 Root 权限", "必须在已 Root 的平板上授权超级用户；未 Root 请使用免权限的「官方精调」。", SB.Amber)
                    RiskConsentItem(Icons.Rounded.WarningAmber, "账号风险", "修改游戏进程内存可能违反用户协议，存在账号受限或封禁风险。强烈建议只用备用账号尝试。", SB.Coral)
                    RiskConsentItem(Icons.Rounded.AutoAwesome, "只改分辨率指令", "仅在《星布谷地》当前进程内写入渲染宽高；不改 APK、资源或存档，也不提供帧率解锁。", SB.Mint)
                    RiskConsentItem(Icons.Rounded.CheckCircle, "指纹不匹配就停止", "三处原始指令字必须与 PlanetPerf v2.3 公开验证值全部一致才会写入；客户端更新后可能失效，届时会安全拦截。", SB.Sky)
                    RiskConsentItem(Icons.Rounded.WarningAmber, "发热与稳定性", "更高分辨率会显著增加 GPU 负载、耗电与发热，可能掉帧、闪退或发热降频。出现异常请立刻停用并重启游戏。", SB.Gold)
                    RiskConsentItem(Icons.Rounded.Refresh, "通常需要重启游戏", "已运行的游戏需要关闭后重新启动，新的渲染分辨率才会生效；未保存的游戏进度可能丢失。", SB.TextSecondary)
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (checked) SB.Mint.copy(alpha = 0.085f) else Color.White.copy(alpha = 0.035f))
                        .border(1.dp, if (checked) SB.Mint.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.085f), RoundedCornerShape(16.dp))
                        .clickable { checked = !checked }
                        .padding(horizontal = 13.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (checked) SB.Mint else Color.White.copy(alpha = 0.04f))
                            .border(1.5.dp, if (checked) SB.Mint else Color.White.copy(alpha = 0.3f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (checked) Icon(Icons.Rounded.Check, contentDescription = null, tint = SB.Ink, modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.width(11.dp))
                    Text(
                        "我已阅读并理解以上风险，自愿承担可能的账号受限、设备发热与兼容性后果。",
                        color = if (checked) SB.TextPrimary else SB.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlineActionButton(
                        text = "取消",
                        onClick = onDismiss,
                        modifier = Modifier.weight(0.8f),
                        height = 52.dp,
                        contentColor = SB.TextSecondary
                    )
                    PrimaryGradientButton(
                        text = if (checked) "我已知悉，继续" else "请先勾选确认",
                        onClick = onAccept,
                        modifier = Modifier.weight(1.25f),
                        enabled = checked,
                        leadingIcon = Icons.Rounded.Shield,
                        height = 52.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun RiskConsentItem(icon: ImageVector, title: String, body: String, tint: Color) {
    Row(Modifier.padding(bottom = 11.dp), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .size(27.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(tint.copy(alpha = 0.11f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = tint, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(body, color = SB.TextSecondary, fontSize = 12.5.sp, lineHeight = 19.5.sp)
        }
    }
}

@Composable
fun RestartGameDialog(
    action: DialogAction,
    state: UiState,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val plan = state.selectedPlan
    val isEnable = action == DialogAction.ENABLE
    val accent = if (isEnable) SB.Mint else SB.Amber
    val title = if (isEnable) "需要重启《星布谷地》" else "停用并恢复原厂渲染"
    val confirmText = if (isEnable) "关闭游戏并应用" else "停用并关闭游戏"
    val body = if (isEnable) {
        "《星布谷地》正在运行（PID ${state.patch.pid ?: "未知"}）。\n\n" +
            "新的渲染分辨率只会在游戏以新进程启动时生效。继续将先关闭当前游戏，再写入「${plan?.tier?.title ?: "所选"}」档 ${plan?.width ?: "?"}×${plan?.height ?: "?"} 并启动。\n\n" +
            "未保存的游戏进度可能丢失。"
    } else {
        "停用会立即删除分辨率配置并停止守护。当前运行中的游戏进程仍保留已写入的内存指令，因此还需要关闭游戏才能立刻恢复原厂渲染。\n\n" +
            "如果不想现在关闭游戏，可以取消，先手动退出游戏再从本应用停用。\n\n" +
            "未保存的游戏进度可能丢失。"
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            DialogSurface(modifier = Modifier.widthIn(max = 560.dp), borderColor = accent.copy(alpha = 0.34f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (isEnable) Icons.Rounded.PlayArrow else Icons.Rounded.Restore,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, color = SB.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        if (isEnable && plan != null) {
                            Spacer(Modifier.height(3.dp))
                            Text("${plan.tier.title}档 · ${plan.width} × ${plan.height}", color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(15.dp))
                Text(body, color = SB.TextSecondary, fontSize = 13.5.sp, lineHeight = 22.sp)
                Spacer(Modifier.height(19.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlineActionButton(
                        text = "取消",
                        onClick = onDismiss,
                        modifier = Modifier.weight(0.85f),
                        height = 52.dp,
                        contentColor = SB.TextSecondary
                    )
                    PrimaryGradientButton(
                        text = confirmText,
                        onClick = onConfirm,
                        modifier = Modifier.weight(1.15f),
                        leadingIcon = if (isEnable) Icons.Rounded.AutoAwesome else Icons.Rounded.Restore,
                        height = 52.dp,
                        colors = if (isEnable) listOf(SB.Mint, Color(0xFF6DD0FF)) else listOf(SB.Amber, SB.Gold)
                    )
                }
            }
        }
    }
}
