package com.starbloom.hd.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.starbloom.hd.BuildConfig
import com.starbloom.hd.core.PatchFingerprint
import com.starbloom.hd.ui.LogEntry
import com.starbloom.hd.ui.RootUi
import com.starbloom.hd.ui.UiState
import com.starbloom.hd.ui.theme.GlassPanel
import com.starbloom.hd.ui.theme.OutlineActionButton
import com.starbloom.hd.ui.theme.PillChip
import com.starbloom.hd.ui.theme.SB
import com.starbloom.hd.ui.theme.SBType
import com.starbloom.hd.ui.theme.ScreenTitle

@Composable
fun SafetyScreen(
    state: UiState,
    onRefreshRoot: () -> Unit,
    onRequestNotifications: () -> Unit,
    onClearLogs: () -> Unit
) {
    val scroll = rememberScrollState()
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 32.dp, vertical = 24.dp)
    ) {
        ScreenTitle(
            overline = "Transparency · Safety · Diagnostics",
            title = "安全与设置",
            subtitle = "原生超清做了什么、没做什么，以及如何随时回到原厂状态。所有运行记录只保存在本机。",
            trailing = {
                PillChip("透明 · 可审计 · 可回退", SB.Sky, leadingDot = true)
            }
        )
        Spacer(Modifier.height(18.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val twoColumns = maxWidth >= 850.dp
            if (twoColumns) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        RiskDisclosure()
                        HowItWorksCard()
                        CreditsCard()
                    }
                    Column(Modifier.weight(0.9f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        AccessCard(state, onRefreshRoot, onRequestNotifications)
                        PrivacyCard()
                        DiagnosticsCard(state.logs, onClearLogs) { text ->
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText("星绘超清运行记录", text))
                            Toast.makeText(context, "运行记录已复制", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    AccessCard(state, onRefreshRoot, onRequestNotifications)
                    RiskDisclosure()
                    HowItWorksCard()
                    PrivacyCard()
                    DiagnosticsCard(state.logs, onClearLogs) { text ->
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText("星绘超清运行记录", text))
                        Toast.makeText(context, "运行记录已复制", Toast.LENGTH_SHORT).show()
                    }
                    CreditsCard()
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = "星绘超清 v${BuildConfig.VERSION_NAME} · 非官方实验性画质工具 · 与米哈游及 PlanetPerf 作者无从属关系",
            style = SBType.Small,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CardHeading(icon: ImageVector, tint: Color, title: String, subtitle: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = SBType.CardTitle, fontSize = 17.sp)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = SBType.Small, fontSize = 11.5.sp)
            }
        }
    }
}

@Composable
private fun RiskDisclosure() {
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0xFF2B2118), Color(0xFF1C1A22), Color(0xFF141B2B))))
            .border(1.dp, SB.Amber.copy(alpha = 0.34f), shape)
            .padding(21.dp)
    ) {
        CardHeading(Icons.Rounded.WarningAmber, SB.Amber, "风险告知 · 请务必阅读", "原生超清是实验性 Root 功能，默认不会自动启用")
        Spacer(Modifier.height(14.dp))
        RiskItem(
            "账号风险",
            "修改游戏进程内存可能违反用户协议，存在账号受限或封禁风险。建议只在备用账号/备用设备上尝试；珍惜主账号的玩家请止步于免 Root 的「官方精调」。",
            SB.Coral
        )
        RiskItem(
            "兼容与验证边界",
            "补丁偏移来自 PlanetPerf v2.3（2026-12-06）对《星布谷地》1.0.0 的公开实现。本软件未在 Root 平板或真实游戏客户端上实机验证；您的客户端若已更新，指令指纹不匹配时会安全拒绝写入，需等待适配。",
            SB.Amber
        )
        RiskItem(
            "性能与稳定性",
            "更高分辨率会明显增加 GPU 占用、耗电与发热，可能造成掉帧、卡顿、闪退或发热降频。出现异常请立刻停用、关闭游戏并重启设备；不要边充电边长时间高负载游玩。",
            SB.Gold
        )
        RiskItem(
            "功能边界与非官方声明",
            "本软件只尝试修改《星布谷地》的渲染宽高；不提供帧率解锁、自动操作、修改客户端/资源包、设备伪装或绕过反作弊等功能，与米哈游及 PlanetPerf 作者均无从属或背书关系。",
            SB.Sky
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "继续即表示你理解：本软件按“现状”提供，不保证效果、稳定性或账号安全。如不同意任何一条，请不要启用原生超清。",
            color = Color(0xFFFFD9A8),
            fontSize = 12.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun RiskItem(title: String, body: String, color: Color) {
    Row(modifier = Modifier.padding(bottom = 11.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 6.dp).size(6.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = color, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(body, color = SB.TextSecondary, fontSize = 12.5.sp, lineHeight = 19.5.sp)
        }
    }
}

@Composable
private fun HowItWorksCard() {
    GlassPanel(Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(21.dp)) {
        CardHeading(Icons.Rounded.Shield, SB.Mint, "原生超清如何工作", "只改渲染分辨率；所有写入都发生在游戏进程的内存中")
        Spacer(Modifier.height(15.dp))
        InfoStep(
            "01", "定位游戏进程", SB.Mint,
            "守护进程每秒巡检受支持的包名，在 /proc/<pid>/maps 中定位 libunity.so 的映射基址。"
        )
        InfoStep(
            "02", "三重原始指纹闸门", SB.Mint,
            "先读取三处原始指令字，必须全部与公开验证值一致才继续；任一不符立刻记为「已拦截」，不写入任何字节。"
        )
        Spacer(Modifier.height(2.dp))
        Row(Modifier.padding(start = 39.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GuardChip("A", PatchFingerprint.guardHex(PatchFingerprint.OFFSET_GUARD_A))
            GuardChip("B", PatchFingerprint.guardHex(PatchFingerprint.OFFSET_GUARD_B))
            GuardChip("C", PatchFingerprint.guardHex(PatchFingerprint.OFFSET_GUARD_C))
        }
        InfoStep(
            "03", "只写入分辨率例程", SB.Sky,
            "在三个代码洞生成 ARM64 渲染宽高例程，再把三处调用点重定向过去。不碰帧率变量、存档、资源、APK 或系统显示设置。"
        )
        InfoStep(
            "04", "逐字节回读校验", SB.Sky,
            "写入后回读三段代码洞（28 + 28 + 16 字节）与三个分支字（12 字节），共 84 字节全部一致才报告「已生效」。"
        )
        InfoStep(
            "05", "可逆退出", SB.Gold,
            "点「停用并恢复原厂」会停止守护并删除配置，同时关闭正在运行的游戏；该进程里的修改随退出消失，下次启动即原厂渲染。"
        )
    }
}

@Composable
private fun InfoStep(number: String, title: String, accent: Color, body: String) {
    Row(Modifier.padding(bottom = 12.dp), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(29.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(accent.copy(alpha = 0.115f))
                .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(number, color = accent, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = SB.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(body, color = SB.TextSecondary, fontSize = 12.5.sp, lineHeight = 19.5.sp)
        }
    }
}

@Composable
private fun GuardChip(letter: String, hex: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(letter, color = SB.Mint.copy(alpha = 0.8f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(5.dp))
        Text(hex, color = SB.TextSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
    }
}

@Composable
private fun AccessCard(state: UiState, onRefreshRoot: () -> Unit, onRequestNotifications: () -> Unit) {
    val root = state.root
    GlassPanel(Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp)) {
        CardHeading(Icons.Rounded.Lock, SB.Mint, "权限与状态", "只申请必要权限；通知完全可选")
        Spacer(Modifier.height(15.dp))
        AccessRow(
            icon = Icons.Rounded.Shield,
            title = "Root 权限",
            value = when (root) {
                RootUi.Checking -> "检测中…"
                is RootUi.Ready -> "已授权 · ${root.modeLabel}"
                is RootUi.NotReady -> "未授权"
            },
            valueColor = when (root) {
                is RootUi.Ready -> SB.Mint
                is RootUi.NotReady -> SB.Amber
                else -> SB.Sky
            },
            body = when (root) {
                is RootUi.NotReady -> root.message
                is RootUi.Ready -> "通过 superuser 执行本应用自带的守护、校验与停用脚本。"
                else -> "正在向 Root 管理器请求身份，请留意授权弹窗。"
            }
        )
        Spacer(Modifier.height(10.dp))
        AccessRow(
            icon = if (state.notificationsAllowed) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
            title = "状态通知",
            value = if (state.notificationsAllowed) "已允许" else "未允许",
            valueColor = if (state.notificationsAllowed) SB.Mint else SB.TextMuted,
            body = "开启守护时显示一条低优先级常驻通知，方便从游戏快速回到本应用停用；拒绝不影响核心功能。"
        )
        Spacer(Modifier.height(13.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlineActionButton(
                text = "重新检测 Root",
                onClick = onRefreshRoot,
                leadingIcon = Icons.Rounded.Refresh,
                enabled = !state.busy,
                height = 44.dp,
                modifier = Modifier.weight(1f)
            )
            if (!state.notificationsAllowed) {
                OutlineActionButton(
                    text = "允许通知",
                    onClick = onRequestNotifications,
                    leadingIcon = Icons.Rounded.NotificationsActive,
                    enabled = !state.busy,
                    height = 44.dp,
                    contentColor = SB.MintSoft,
                    borderColor = SB.Mint.copy(alpha = 0.28f),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AccessRow(icon: ImageVector, title: String, value: String, valueColor: Color, body: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(Color.White.copy(alpha = 0.035f))
            .padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(icon, contentDescription = null, tint = valueColor.copy(alpha = 0.9f), modifier = Modifier.padding(top = 1.dp).size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = SB.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(value, color = valueColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(4.dp))
            Text(body, color = SB.TextMuted, fontSize = 11.5.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun PrivacyCard() {
    GlassPanel(
        Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(19.dp),
        background = Brush.linearGradient(listOf(Color(0xD90F2438), Color(0xD90A1929)))
    ) {
        CardHeading(Icons.Rounded.Lock, SB.Sky, "隐私与数据", "所有内容都留在这台平板上")
        Spacer(Modifier.height(11.dp))
        PrivacyLine("不申请网络权限：没有统计 SDK、广告、账号系统或云端上传。")
        PrivacyLine("界面偏好、风险确认与精调进度保存在应用私有 SharedPreferences。")
        PrivacyLine("守护脚本、配置与运行日志只写入 root 目录 /data/adb/starbloom_hd；不读取聊天、相册或存档。")
        PrivacyLine("停用会删除配置与守护，保留脚本和 patch.log 便于排查；卸载应用后如仍残留，可用 Root 文件管理器删除该目录。")
    }
}

@Composable
private fun PrivacyLine(text: String) {
    Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 6.dp).size(5.dp).clip(CircleShape).background(SB.Sky.copy(alpha = 0.8f)))
        Spacer(Modifier.width(8.dp))
        Text(text, color = SB.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun DiagnosticsCard(logs: List<LogEntry>, onClearLogs: () -> Unit, onCopy: (String) -> Unit) {
    val scrollState = rememberScrollState()
    GlassPanel(Modifier.fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(SB.Violet.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.BugReport, contentDescription = null, tint = SB.Violet, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("运行记录", style = SBType.CardTitle, fontSize = 17.sp)
                Text("最近 ${logs.size} 条 · 仅本机可见", style = SBType.Small, fontSize = 11.5.sp)
            }
            DiagnosticsIconButton(Icons.Rounded.ContentCopy, "复制运行记录") {
                val text = logs.joinToString("\n") { "[${it.time}] [${it.channel}] ${it.message}" }
                onCopy(text.ifBlank { "星绘超清：暂无运行记录" })
            }
            Spacer(Modifier.width(7.dp))
            DiagnosticsIconButton(Icons.Rounded.DeleteSweep, "清空运行记录", enabled = logs.isNotEmpty(), onClick = onClearLogs)
        }
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 330.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(Color(0xFF071322).copy(alpha = 0.72f))
                .border(1.dp, Color.White.copy(alpha = 0.055f), RoundedCornerShape(15.dp))
                .verticalScroll(scrollState)
                .padding(12.dp)
        ) {
            if (logs.isEmpty()) {
                Text("暂无运行记录", style = SBType.Small)
            } else {
                logs.forEachIndexed { index, entry ->
                    LogRow(entry)
                    if (index != logs.lastIndex) {
                        Spacer(Modifier.height(7.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsIconButton(icon: ImageVector, description: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (enabled) 0.055f else 0.025f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = if (enabled) SB.TextSecondary else SB.TextMuted.copy(alpha = 0.45f), modifier = Modifier.size(17.dp))
    }
}

@Composable
private fun LogRow(entry: LogEntry) {
    val color = when (entry.channel) {
        "Root", "引擎" -> SB.Mint
        "守护", "状态" -> SB.Sky
        "安全", "通知" -> SB.Gold
        "画质" -> SB.Violet
        "游戏" -> SB.MintSoft
        else -> SB.TextMuted
    }
    Row(verticalAlignment = Alignment.Top) {
        Text(
            text = entry.time,
            color = SB.TextMuted.copy(alpha = 0.85f),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.5.sp,
            lineHeight = 17.sp,
            modifier = Modifier.width(54.dp)
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(color.copy(alpha = 0.12f))
                .padding(horizontal = 6.dp, vertical = 1.dp)
        ) {
            Text(entry.channel, color = color, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, lineHeight = 15.sp)
        }
        Spacer(Modifier.width(7.dp))
        Text(
            text = entry.message,
            color = SB.TextSecondary,
            fontSize = 11.5.sp,
            lineHeight = 17.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CreditsCard() {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    GlassPanel(
        Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(19.dp),
        background = Brush.linearGradient(listOf(Color(0xCC10263B), Color(0xCC0A1A2C)))
    ) {
        CardHeading(Icons.Rounded.AutoAwesome, SB.Gold, "致谢与许可", "站在公开、可审计的工作之上")
        Spacer(Modifier.height(10.dp))
        Text(
            "原生超清的内存偏移、指令编码与补丁方案参考并改编自开源项目 PlanetPerf v2.3（作者 ShuimoqingzhuAql，MIT License）。本应用只保留分辨率路径，并新增独立的平板档位换算、分区校验、回读验证与停用清理。",
            color = SB.TextSecondary,
            fontSize = 12.sp,
            lineHeight = 19.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "官方精调清单整理自 GameWith 攻略、《星布谷地》玩家社区与 Reddit 公开讨论；具体设置名称与效果以你的游戏版本为准。",
            color = SB.TextSecondary,
            fontSize = 12.sp,
            lineHeight = 19.sp
        )
        Spacer(Modifier.height(11.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(15.dp), verticalAlignment = Alignment.CenterVertically) {
            CreditsLink("PlanetPerf 源码 ↗") {
                runCatching { uriHandler.openUri("https://github.com/ShuimoqingzhuAql/PlanetPerf") }
                    .onFailure { Toast.makeText(context, "没有可打开链接的浏览器", Toast.LENGTH_SHORT).show() }
            }
            CreditsLink("MIT License · 第三方声明随交付文档提供") {}
        }
    }
}

@Composable
private fun CreditsLink(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        color = SB.SkySoft,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp)
    )
}
