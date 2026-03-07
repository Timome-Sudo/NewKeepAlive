package com.timome.newkeepalive

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat

class KeepAliveService : Service() {

    private var handler: Handler? = null
    private var runnable: Runnable? = null
    private var interval: Long = 0
    private var packageName: String = ""
    private var isRunning = false

    companion object {
        const val ACTION_START = "com.timome.newkeepalive.ACTION_START"
        const val ACTION_STOP = "com.timome.newkeepalive.ACTION_STOP"
        const val EXTRA_INTERVAL = "interval"
        const val EXTRA_PACKAGE_NAME = "package_name"
        const val NOTIFICATION_ID = 1001
        const val CHANNEL_ID = "keep_alive_channel"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                interval = intent.getLongExtra(EXTRA_INTERVAL, 0)
                packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: ""
                startKeepAlive()
            }
            ACTION_STOP -> {
                stopKeepAlive()
            }
        }
        return START_STICKY
    }

    private fun startKeepAlive() {
        if (isRunning || interval <= 0 || packageName.isEmpty()) return

        isRunning = true
        handler = Handler(Looper.getMainLooper())

        runnable = object : Runnable {
            override fun run() {
                if (!isRunning) return

                // 检查并重启悬浮窗服务
                checkAndRestartFloatService()

                launchApp(packageName)

                handler?.postDelayed(this, interval)
            }
        }

        handler?.post(runnable!!)

        // 启动前台服务
        startForeground(NOTIFICATION_ID, createNotification())
    }

    private fun checkAndRestartFloatService() {
        // 检查悬浮窗服务是否运行
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val services = activityManager.getRunningServices(Integer.MAX_VALUE)
        val isFloatServiceRunning = services.any { it.service.className == KeepAliveFloatService::class.java.name }

        if (!isFloatServiceRunning) {
            // 重启悬浮窗服务
            val floatIntent = Intent(this, KeepAliveFloatService::class.java).apply {
                action = KeepAliveFloatService.ACTION_START
            }
            startService(floatIntent)
        }
    }

    private fun stopKeepAlive() {
        isRunning = false
        runnable?.let { handler?.removeCallbacks(it) }
        runnable = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun launchApp(packageName: String) {
        try {
            val intent = packageManager.getLaunchIntentForPackage(packageName)
            intent?.let {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(it)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "保活服务",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "保活服务通知"
            }

            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        // 获取应用名称
        val appName = try {
            packageManager.getApplicationLabel(
                packageManager.getApplicationInfo(packageName, 0)
            ).toString()
        } catch (e: Exception) {
            packageName
        }

        // 转换间隔为秒
        val intervalSeconds = interval / 1000

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("保活服务运行中")
            .setContentText("正在保持应用：$appName（间隔：${intervalSeconds}秒）")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        stopKeepAlive()
    }
}