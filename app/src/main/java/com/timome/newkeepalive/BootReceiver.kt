package com.timome.newkeepalive

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == "android.intent.action.QUICKBOOT_POWERON") {

            // 检查是否启用了开机自启动
            val prefs = context.getSharedPreferences("KeepAlivePrefs", Context.MODE_PRIVATE)
            val autoStartEnabled = prefs.getBoolean("auto_start_enabled", false)

            if (autoStartEnabled) {
                val interval = prefs.getLong("interval", 7000) // 默认7秒
                val packageName = prefs.getString("package_name", "")

                if (!packageName.isNullOrEmpty()) {
                    // 延迟启动服务，确保系统完全启动
                    Handler(Looper.getMainLooper()).postDelayed({
                        val serviceIntent = Intent(context, KeepAliveService::class.java).apply {
                            action = KeepAliveService.ACTION_START
                            putExtra(KeepAliveService.EXTRA_INTERVAL, interval)
                            putExtra(KeepAliveService.EXTRA_PACKAGE_NAME, packageName)
                        }
                        context.startForegroundService(serviceIntent)
                    }, 3000) // 延迟3秒启动
                }
            }
        }
    }
}