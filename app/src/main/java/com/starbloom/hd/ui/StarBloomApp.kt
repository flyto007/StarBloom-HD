package com.starbloom.hd.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.starbloom.hd.BuildConfig
import com.starbloom.hd.R
import com.starbloom.hd.core.PatchRunState
import com.starbloom.hd.ui.screens.BoostScreen
import com.starbloom.hd.ui.screens.SafetyScreen
import com.starbloom.hd.ui.screens.TuneScreen
import com.starbloom.hd.ui.theme.PillChip
import com.starbloom.hd.ui.theme.SB
import com.starbloom.hd.ui.theme.SBType
import com.starbloom.hd.ui.theme.StarryBackdrop
import kotlinx.coroutines.launch

@Composable
fun StarBloomApp(viewModel: MainViewModel) {
    val state by viewModel.ui.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.onNotificationPermissionResult()
    }
    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.onNotificationPermissionResult()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Message -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    launch { snackbarHostState.showSnackbar(event.text) }
                }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(SB.BgDeep)) {
        StarryBackdrop(Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val compact = maxWidth < 840.dp
                if (compact) {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            PageCrossfade(state, viewModel, requestNotifications)
                        }
                        BottomNavigationBar(current = state.page, onSelect = viewModel::setPage)
                    }
                } else {
                    Row(Modifier.fillMaxSize()) {
                        SideRail(state = state, onSelect = viewModel::setPage)
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            PageCrossfade(state, viewModel, requestNotifications)
                        }
                    }
                }
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = if (compact) 86.dp else 18.dp
                        )
                        .widthIn(max = 620.dp)
                ) { data ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(17.dp))
                            .background(Color(0xF51A344D))
                            .border(1.dp, SB.Mint.copy(alpha = 0.26f), RoundedCornerShape(17.dp))
                            .padding(horizontal = 15.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = SB.Mint, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(9.dp))
                        Text(data.visuals.message, color = SB.TextPrimary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (state.showRiskDialog) {
        RiskConsentDialog(
            onDismiss = viewModel::dismissRiskDialog,
            onAccept = viewModel::acceptRiskAndContinue
        )
    }
    if (state.showRestartDialog) {
        RestartGameDialog(
            action = state.restartDialogAction,
            state = state,
            onDismiss = viewModel::dismissRestartDialog,
            onConfirm = viewModel::confirmRestartDialog
        )
    }
}

@Composable
private fun PageCrossfade(state: UiState, viewModel: MainViewModel, onRequestNotifications: () -> Unit) {
    Crossfade(targetState = state.page, animationSpec = tween(durationMillis = 210), label = "page") { page ->
        when (page) {
            AppPage.BOOST -> BoostScreen(
                state = state,
                onSelectTier = viewModel::selectTier,
                onPrimary = viewModel::onPrimaryAction,
                onDisable = viewModel::onDisableAction,
                onRefreshRoot = viewModel::refreshRootStatus,
                onNavigateSafety = { viewModel.setPage(AppPage.SAFETY) },
                onRequestNotifications = onRequestNotifications
            )

            AppPage.TUNE -> TuneScreen(
                state = state,
                onToggleTip = viewModel::toggleTuneTip,
                onResetProgress = viewModel::resetTuneProgress,
                onLaunchGame = viewModel::launchGame,
                onGoBoost = { viewModel.setPage(AppPage.BOOST) }
            )

            AppPage.SAFETY -> SafetyScreen(
                state = state,
                onRefreshRoot = viewModel::refreshRootStatus,
                onRequestNotifications = onRequestNotifications,
                onClearLogs = viewModel::clearLogs
            )
        }
    }
}

@Composable
private fun SideRail(state: UiState, onSelect: (AppPage) -> Unit) {
    Column(
        modifier = Modifier
            .width(238.dp)
            .fillMaxHeight()
            .background(Color(0x8C040D1A))
            .padding(horizontal = 18.dp, vertical = 22.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            Image(
                painter = painterResource(id = R.drawable.ic_brand),
                contentDescription = "星绘超清图标",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(15.dp))
            )
            Spacer(Modifier.width(11.dp))
            Column {
                Text("星绘超清", style = SBType.Brand, fontSize = 22.sp)
                Spacer(Modifier.height(1.dp))
                Text("STARBLOOM HD", color = SB.Mint.copy(alpha = 0.85f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "《星布谷地》平板画质增强",
            color = SB.TextMuted,
            fontSize = 11.5.sp,
            modifier = Modifier.padding(horizontal = 5.dp)
        )
        Spacer(Modifier.height(27.dp))
        Text(
            "工作台",
            color = SB.TextMuted.copy(alpha = 0.8f),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.6.sp,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
        Spacer(Modifier.height(9.dp))
        AppPage.entries.forEach { page ->
            RailItem(page = page, selected = state.page == page, state = state, onClick = { onSelect(page) })
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.weight(1f))
        RailStatus(state)
        Spacer(Modifier.height(14.dp))
        Text(
            "v${BuildConfig.VERSION_NAME} · 非官方实验性工具\n仅供学习研究与备用设备体验",
            color = SB.TextMuted.copy(alpha = 0.8f),
            fontSize = 10.5.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
}

private fun pageIcon(page: AppPage): ImageVector = when (page) {
    AppPage.BOOST -> Icons.Rounded.AutoAwesome
    AppPage.TUNE -> Icons.Rounded.Tune
    AppPage.SAFETY -> Icons.Rounded.Shield
}

@Composable
private fun RailItem(page: AppPage, selected: Boolean, state: UiState, onClick: () -> Unit) {
    val shape = RoundedCornerShape(17.dp)
    val background = if (selected) {
        Brush.horizontalGradient(listOf(SB.Mint, Color(0xFF72D7FF)))
    } else {
        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .then(if (selected) Modifier else Modifier.border(1.dp, Color.Transparent, shape))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = pageIcon(page),
            contentDescription = null,
            tint = if (selected) SB.Ink else SB.TextSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(11.dp))
        Text(
            text = page.title,
            color = if (selected) SB.Ink else SB.TextSecondary,
            fontSize = 14.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        if (page == AppPage.BOOST && state.patch.configPresent) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (selected) SB.Ink.copy(alpha = 0.75f) else (if (state.patch.alive) SB.Mint else SB.Amber))
            )
        } else if (page == AppPage.TUNE && state.checkedTuneIds.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) SB.Ink.copy(alpha = 0.12f) else SB.Mint.copy(alpha = 0.12f))
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            ) {
                Text(
                    state.checkedTuneIds.size.toString(),
                    color = if (selected) SB.Ink else SB.Mint,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun RailStatus(state: UiState) {
    val status = state.patch
    val (color, title, subtitle) = when {
        state.root is RootUi.Checking -> Triple(SB.Sky, "正在检测 Root", "请稍候…")
        state.root is RootUi.NotReady -> Triple(SB.Amber, "未授权 Root", "官方精调仍然可用")
        !status.configPresent -> Triple(SB.Mint, "引擎待命", "Root 已就绪 · 尚未开启超清")
        status.state == PatchRunState.MISMATCH -> Triple(SB.Amber, "版本指纹不匹配", "已安全拦截 · 未写入内存")
        status.state == PatchRunState.WRITE_FAILED -> Triple(SB.Coral, "写入校验失败", "停用并重启游戏后重试")
        !status.alive -> Triple(SB.Amber, "守护进程未运行", "正在尝试自动恢复…")
        status.state == PatchRunState.APPLIED || status.state == PatchRunState.ALREADY ->
            Triple(SB.Mint, "原生超清生效中", "${status.targetWidth}×${status.targetHeight} · PID ${status.pid ?: "?"}")
        else -> Triple(SB.Sky, "原生超清守护中", "${status.targetWidth}×${status.targetHeight} · 等待游戏启动")
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.045f))
            .border(1.dp, Color.White.copy(alpha = 0.075f), RoundedCornerShape(18.dp))
            .padding(horizontal = 13.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(8.dp))
            Text(title, color = SB.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = SB.TextMuted, fontSize = 10.5.sp, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun BottomNavigationBar(current: AppPage, onSelect: (AppPage) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xF2071323))
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.075f)))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AppPage.entries.forEach { page ->
                val selected = page == current
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(15.dp))
                        .background(if (selected) SB.Mint.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable { onSelect(page) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        pageIcon(page),
                        contentDescription = null,
                        tint = if (selected) SB.Mint else SB.TextMuted,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        page.title,
                        color = if (selected) SB.Mint else SB.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
