package com.starbloom.hd.ui

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.starbloom.hd.MainActivity
import com.starbloom.hd.R
import com.starbloom.hd.core.PatchRunState
import com.starbloom.hd.core.PatchStatus

/** Quiet ongoing reminder while the rooted resolution watcher is enabled. */
class PatchNotifier(private val context: Context) {

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "原生超清守护",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "显示原生超清引擎是否开启，点按可回到星绘超清管理"
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
            }
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    fun hasPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

    fun show(status: PatchStatus, tierTitle: String): Boolean {
        ensureChannel()
        if (!hasPermission()) return false
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pending = PendingIntent.getActivity(
            context,
            NOTIFICATION_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stateLine = when (status.state) {
            PatchRunState.APPLIED, PatchRunState.ALREADY ->
                "已在 PID ${status.pid ?: "?"} 生效 · 可回调查看或停用"
            PatchRunState.WAITING_GAME -> "等待《星布谷地》启动后自动应用"
            PatchRunState.MISMATCH -> "版本不匹配，已安全拦截，未写入"
            PatchRunState.WRITE_FAILED -> "写入校验失败，请打开应用处理"
            else -> status.state.label
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_bloom)
            .setColor(0xFF6EF2D2.toInt())
            .setContentTitle("星绘超清 · ${tierTitle} ${status.targetWidth}×${status.targetHeight}")
            .setContentText(stateLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$stateLine\n点按打开星绘超清，可切换档位、停用或查看诊断。"))
            .setContentIntent(pending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancel() {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }

    private companion object {
        const val CHANNEL_ID = "starbloom_native_watch"
        const val NOTIFICATION_ID = 20262
        const val NOTIFICATION_REQUEST_CODE = 1002
    }
}
