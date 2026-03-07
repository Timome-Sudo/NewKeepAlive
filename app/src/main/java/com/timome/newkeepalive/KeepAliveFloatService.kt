package com.timome.newkeepalive

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout

class KeepAliveFloatService : Service() {

    private var windowManager: WindowManager? = null
    private var floatView: View? = null

    companion object {
        const val ACTION_START = "com.timome.newkeepalive.ACTION_START_FLOAT"
        const val ACTION_STOP = "com.timome.newkeepalive.ACTION_STOP_FLOAT"
    }

    override fun onCreate() {
        super.onCreate()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                startFloatWindow()
            }
            ACTION_STOP -> {
                stopFloatWindow()
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun startFloatWindow() {
        if (floatView != null) return

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        // 创建1x1像素的透明悬浮窗
        floatView = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(1, 1)
        }

        val params = WindowManager.LayoutParams(
            1, 1,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_INSET_DECOR,
            PixelFormat.TRANSLUCENT
        )

        params.gravity = Gravity.START or Gravity.TOP
        params.x = 0
        params.y = 0

        try {
            windowManager?.addView(floatView, params)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun stopFloatWindow() {
        try {
            floatView?.let {
                windowManager?.removeView(it)
                floatView = null
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        stopFloatWindow()
    }
}