package com.starbloom.hd.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.starbloom.hd.data.SettingsStore

/**
 * Restores the already-enabled watcher after reboot. It never enables the
 * experimental engine by itself; it only continues what the user opted into.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val appContext = context.applicationContext
        val pending = goAsync()
        Thread({
            try {
                val store = SettingsStore(appContext)
                if (!store.load().patchEnabled) return@Thread
                val shell = RootShellHolder.get(appContext)
                val check = shell.detectRoot()
                if (check !is RootCheck.Granted) return@Thread
                PatchManager(appContext).ensureDaemonRunning(copyAsset = true)
            } catch (_: Throwable) {
                // Best effort only; the user can reopen the app to restart the watcher.
            } finally {
                pending.finish()
            }
        }, "starbloom-boot").start()
    }
}
