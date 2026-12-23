package com.starbloom.hd.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.starbloom.hd.ui.TuneGuide
import com.starbloom.hd.ui.TuneTip
import com.starbloom.hd.ui.UiState
import com.starbloom.hd.ui.theme.GlassPanel
import com.starbloom.hd.ui.theme.GradientProgressBar
import com.starbloom.hd.ui.theme.OutlineActionButton
import com.starbloom.hd.ui.theme.PillChip
import com.starbloom.hd.ui.theme.PrimaryGradientButton
import com.starbloom.hd.ui.theme.SB
import com.starbloom.hd.ui.theme.SBType
import com.starbloom.hd.ui.theme.ScreenTitle
import kotlin.math.min

@Composable
fun TuneScreen(
    state: UiState,
    onToggleTip: (String) -> Unit,
    onResetProgress: () -> Unit,
    onLaunchGame: () -> Unit,
    onGoBoost: () -> Unit
) {
    val scroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 32.dp, vertical = 24.dp)
    ) {
        ScreenTitle(
            overline = "Official Settings · No Root Required",
            title = "官方精调",
            subtitle = "不用 Root，先用游戏自带的画质设置把清晰度拉回它应有的水平。零权限、可随时改回。",
            trailing = {
                PillChip("零权限 · 最稳妥", SB.Mint, leadingDot = true)
            }
        )
        Spacer(Modifier.height(18.dp))
        TuneHero()
        Spacer(Modifier.height(16.dp))
        TuneProgress(state, onResetProgress)
        Spacer(Modifier.height(16.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val twoColumns = maxWidth >= 800.dp
            if (twoColumns) {
                val tips = TuneGuide.tips
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(15.dp), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                        tips.forEachIndexed { index, tip ->
                            if (index % 2 == 0) TuneTipCard(tip, index, tip.id in state.checkedTuneIds, onToggleTip)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                        tips.forEachIndexed { index, tip ->
                            if (index % 2 == 1) TuneTipCard(tip, index, tip.id in state.checkedTuneIds, onToggleTip)
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    TuneGuide.tips.forEachIndexed { index, tip ->
                        TuneTipCard(tip, index, tip.id in state.checkedTuneIds, onToggleTip)
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        TuneFooter(state, onLaunchGame, onGoBoost)
        Spacer(Modifier.height(18.dp))
        Text(
            text = "设置项名称、可选档位与推荐值来自公开攻略与玩家社区反馈，不同版本、机型可能略有差异，请以游戏内实际界面为准。\n调高画质会增加 GPU 负载与发热；如遇掉帧或过热，请优先降低阴影、特效与同屏人数。",
            style = SBType.Small,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
        )
    }
}

@Composable
private fun TuneHero() {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF143F4C), Color(0xFF102C48), Color(0xFF151E3E)),
                    start = Offset(0f, 0f),
                    end = Offset(1200f, 420f)
                )
            )
            .border(1.dp, Brush.linearGradient(listOf(SB.Mint.copy(alpha = 0.38f), Color.White.copy(alpha = 0.07f), SB.Gold.copy(alpha = 0.16f))), shape)
            .padding(22.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SB.Mint.copy(alpha = 0.13f))
                    .border(1.dp, SB.Mint.copy(alpha = 0.24f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = SB.Mint, modifier = Modifier.size(27.dp))
            }
            Spacer(Modifier.width(15.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("先把官方设置调对", fontSize = 21.sp, fontWeight = FontWeight.Bold, color = SB.TextPrimary)
                    Spacer(Modifier.width(10.dp))
                    PillChip("官方功能", SB.Mint, fontSize = 10, leadingDot = true)
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    "《星布谷地》的画质预设、渲染精度、抗锯齿与锐度都会改变最终观感。很多平板首次进入时会给出偏保守的默认值——先把「渲染精度」和「画质」设为高，再按芯片与散热逐项取舍，是风险最低、收益最直接的第一步。",
                    color = SB.TextSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 22.sp
                )
                Spacer(Modifier.height(13.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    TuneHeroTag("不修改游戏内存")
                    TuneHeroTag("不需要 Root")
                    TuneHeroTag("随时可在游戏内改回")
                }
            }
        }
    }
}

@Composable
private fun TuneHeroTag(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = SB.Mint, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, color = SB.TextSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun TuneProgress(state: UiState, onReset: () -> Unit) {
    val total = TuneGuide.tips.size
    val done = state.checkedTuneIds.count { id -> TuneGuide.tips.any { it.id == id } }
    val progress = state.tuneProgress
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 5.2.dp.toPx()
                    val inset = stroke / 2
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(
                        color = Color.White.copy(alpha = 0.07f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    if (progress > 0f) {
                        drawArc(
                            brush = Brush.sweepGradient(listOf(SB.Mint, SB.Sky, SB.Mint)),
                            startAngle = -90f,
                            sweepAngle = 360f * progress.coerceIn(0f, 1f),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                }
                Text(
                    text = "${(progress * 100).toInt()}%",
                    color = SB.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("精调进度", style = SBType.CardTitle, fontSize = 17.sp)
                Spacer(Modifier.height(3.dp))
                Text(
                    if (done == 0) "还没有确认的项目。对照下面的清单，一项项在游戏里调好并回来打勾。"
                    else "已完成 $done / $total 项。勾选状态只保存在这台平板，随时可以重置。",
                    style = SBType.Body,
                    fontSize = 13.sp,
                    color = SB.TextSecondary
                )
            }
            if (done > 0) {
                Spacer(Modifier.width(12.dp))
                OutlineActionButton(
                    text = "重置",
                    onClick = onReset,
                    leadingIcon = Icons.Rounded.Refresh,
                    height = 40.dp,
                    contentColor = SB.TextSecondary
                )
            }
        }
        Spacer(Modifier.height(13.dp))
        GradientProgressBar(progress = progress, height = 6.dp)
    }
}

@Composable
private fun TuneTipCard(tip: TuneTip, index: Int, checked: Boolean, onToggle: (String) -> Unit) {
    val accent = when (index % 3) {
        0 -> SB.Mint
        1 -> SB.Sky
        else -> SB.Gold
    }
    val shape = RoundedCornerShape(21.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (checked) Brush.linearGradient(listOf(accent.copy(alpha = 0.105f), Color(0xEE0D2034)))
                else Brush.linearGradient(listOf(Color(0xEE122A41), Color(0xEE0C1D30)))
            )
            .border(1.dp, if (checked) accent.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.075f), shape)
            .clickable { onToggle(tip.id) }
            .padding(15.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(accent.copy(alpha = 0.13f))
                .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = (index + 1).toString().padStart(2, '0'),
                color = accent,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = tip.title,
                    color = SB.TextPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(accent.copy(alpha = 0.135f))
                        .border(1.dp, accent.copy(alpha = 0.20f), RoundedCornerShape(9.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "推荐 · ${tip.recommended}",
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Text(tip.why, color = SB.TextSecondary, fontSize = 13.sp, lineHeight = 20.sp)
            if (tip.note != null) {
                Spacer(Modifier.height(7.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Rounded.Info,
                        contentDescription = null,
                        tint = SB.Gold.copy(alpha = 0.85f),
                        modifier = Modifier.padding(top = 2.dp).size(13.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(tip.note, color = SB.TextMuted, fontSize = 11.5.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(9.dp))
            Text(
                text = if (checked) "已确认 · 点按可取消" else "在游戏内设置好后，点按卡片标记完成",
                color = if (checked) accent.copy(alpha = 0.9f) else SB.TextMuted.copy(alpha = 0.78f),
                fontSize = 11.sp
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .padding(top = 1.dp)
                .size(24.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (checked) accent else Color.White.copy(alpha = 0.035f))
                .border(1.5.dp, if (checked) accent else Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(Icons.Rounded.Check, contentDescription = "已完成", tint = SB.Ink, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun TuneFooter(state: UiState, onLaunchGame: () -> Unit, onGoBoost: () -> Unit) {
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
        background = Brush.linearGradient(listOf(Color(0xEE17304A), Color(0xEE0C1C30))),
        borderColor = SB.Sky.copy(alpha = 0.22f)
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxWidth < 640.dp
            val copy: @Composable (Modifier) -> Unit = { modifier ->
                Column(modifier) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = SB.Gold, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("调好之后，去游戏里验收", style = SBType.CardTitle, fontSize = 17.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "进入同一处场景，比较角色轮廓、草木、远处建筑与文字的清晰度。如果官方最高档仍不能满足你，再尝试原生超清引擎（需 Root、有风险）。",
                        color = SB.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )
                }
            }
            val buttons: @Composable () -> Unit = {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlineActionButton(
                        text = "了解原生超清",
                        onClick = onGoBoost,
                        leadingIcon = Icons.Rounded.AutoAwesome,
                        height = 48.dp,
                        contentColor = SB.MintSoft
                    )
                    PrimaryGradientButton(
                        text = if (state.game.installed) "启动星布谷地" else "未检测到游戏",
                        onClick = onLaunchGame,
                        enabled = state.game.installed,
                        leadingIcon = Icons.Rounded.PlayArrow,
                        height = 48.dp
                    )
                }
            }
            if (compact) {
                Column {
                    copy(Modifier.fillMaxWidth())
                    Spacer(Modifier.height(14.dp))
                    buttons()
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    copy(Modifier.weight(1f))
                    buttons()
                }
            }
        }
    }
}
