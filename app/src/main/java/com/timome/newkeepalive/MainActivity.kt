package com.timome.newkeepalive

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.timome.newkeepalive.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val selectedApps = mutableListOf<AppInfo>()
    private lateinit var adapter: AppAdapter
    private var isServiceRunning = false
    private var currentInterval: Long = 0
    private var progressHandler: Handler? = null
    private var progressRunnable: Runnable? = null
    private var currentTime: Long = 0
    private var isWaitingForPermission = false // 是否正在等待权限授权
    private var pendingInterval: Long = 0 // 待启动的间隔时间
    private var pendingPackageName: String = "" // 待启动的应用包名

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)

        setupViews()
    }

    private fun setupViews() {
        // 选择应用按钮
        binding.btnSelectApp.setOnClickListener {
            val intent = Intent(this, AppSelectorActivity::class.java)
            startActivityForResult(intent, REQUEST_CODE_SELECT_APP)
        }

        // 设置已选择应用的RecyclerView
        adapter = AppAdapter(this, selectedApps,
            getIcon = { packageName ->
                try {
                    packageManager.getApplicationIcon(packageName)
                } catch (e: Exception) {
                    null
                }
            },
            onAppClick = { app ->
                // 可以在这里添加点击事件
            }
        )
        binding.rvSelectedApps.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = this@MainActivity.adapter
        }

        // 启动/停止服务按钮
        binding.btnStartService.setOnClickListener {
            if (isServiceRunning) {
                stopKeepAliveService()
            } else {
                startKeepAliveService()
            }
        }

        // 监听输入框内容变化
        binding.etInterval.setOnKeyListener { _, _, _ ->
            updateButtonState()
            false
        }

        // 开机自启动开关监听
        binding.switchAutoStart.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && selectedApps.isNotEmpty()) {
                // 如果启用开机自启动，且已选择应用，保存当前设置
                val intervalText = binding.etInterval.text.toString()
                val interval = intervalText.toLongOrNull() ?: 7
                saveAutoStartSettings(interval, selectedApps[0].packageName)
            } else if (!isChecked) {
                // 如果禁用，清除保存的设置
                clearAutoStartSettings()
            }
        }

        // 加载保存的设置
        loadAutoStartSettings()
    }

    private fun startKeepAliveService() {
        val intervalText = binding.etInterval.text.toString()
        if (selectedApps.isEmpty()) {
            Toast.makeText(this, R.string.please_select_app, Toast.LENGTH_SHORT).show()
            return
        }

        if (intervalText.isEmpty()) {
            Toast.makeText(this, R.string.please_enter_interval, Toast.LENGTH_SHORT).show()
            return
        }

        val interval = intervalText.toLongOrNull()
        if (interval == null || interval < 7) {
            Toast.makeText(this, R.string.invalid_interval, Toast.LENGTH_SHORT).show()
            return
        }

        // 保存启动参数，以便在权限授权成功后使用
        pendingInterval = interval
        pendingPackageName = selectedApps[0].packageName

        // 检查权限
        if (!checkAndRequestPermissions()) {
            isWaitingForPermission = true
            return
        }

        isWaitingForPermission = false
        startKeepAliveServiceInternal(interval)
    }

    private fun startKeepAliveServiceInternal(interval: Long) {
        currentInterval = interval * 1000 // 转换为毫秒
        val packageName = pendingPackageName

        // 保存开机自启动设置
        saveAutoStartSettings(interval, packageName)

        // 启动保活服务和悬浮窗服务
        val serviceIntent = Intent(this, KeepAliveService::class.java).apply {
            action = KeepAliveService.ACTION_START
            putExtra(KeepAliveService.EXTRA_INTERVAL, currentInterval)
            putExtra(KeepAliveService.EXTRA_PACKAGE_NAME, packageName)
        }
        startForegroundService(serviceIntent)

        val floatIntent = Intent(this, KeepAliveFloatService::class.java).apply {
            action = KeepAliveFloatService.ACTION_START
        }
        startService(floatIntent)

        isServiceRunning = true
        updateServiceButtonState()
        startProgressBar()
    }

    private fun stopKeepAliveService() {
        // 停止保活服务
        val serviceIntent = Intent(this, KeepAliveService::class.java).apply {
            action = KeepAliveService.ACTION_STOP
        }
        startService(serviceIntent)

        // 停止悬浮窗服务
        val floatIntent = Intent(this, KeepAliveFloatService::class.java).apply {
            action = KeepAliveFloatService.ACTION_STOP
        }
        startService(floatIntent)

        isServiceRunning = false
        updateServiceButtonState()
        stopProgressBar()
        
        // 更新保存的状态
        if (selectedApps.isNotEmpty()) {
            val intervalText = binding.etInterval.text.toString()
            val interval = intervalText.toLongOrNull() ?: 7
            saveAutoStartSettings(interval, selectedApps[0].packageName)
        }
    }

    private fun updateServiceButtonState() {
        if (isServiceRunning) {
            binding.btnStartService.text = getString(R.string.stop_service)
        } else {
            binding.btnStartService.text = getString(R.string.start_service)
        }
    }

    private fun updateButtonState() {
        val hasSelectedApp = selectedApps.isNotEmpty()
        val hasInterval = binding.etInterval.text.toString().isNotEmpty()

        // 如果服务正在运行，禁用选择应用按钮
        binding.btnSelectApp.isEnabled = !isServiceRunning
        binding.tilInterval.isEnabled = hasSelectedApp && !isServiceRunning
        binding.btnStartService.isEnabled = hasSelectedApp && hasInterval
        binding.switchAutoStart.isEnabled = hasSelectedApp && !isServiceRunning
    }

    private fun saveAutoStartSettings(interval: Long, packageName: String) {
        val prefs = getSharedPreferences("KeepAlivePrefs", MODE_PRIVATE)
        prefs.edit().apply {
            putBoolean("auto_start_enabled", binding.switchAutoStart.isChecked)
            putBoolean("service_running", isServiceRunning)
            putLong("interval", interval)
            putString("package_name", packageName)
            apply()
        }
    }

    private fun loadAutoStartSettings() {
        val prefs = getSharedPreferences("KeepAlivePrefs", MODE_PRIVATE)
        binding.switchAutoStart.isChecked = prefs.getBoolean("auto_start_enabled", false)
        
        // 恢复间隔时间
        val savedInterval = prefs.getLong("interval", 0)
        if (savedInterval > 0) {
            val intervalSeconds = savedInterval / 1000
            binding.etInterval.setText(intervalSeconds.toString())
        }
        
        // 恢复应用选择
        val savedPackageName = prefs.getString("package_name", "")
        if (!savedPackageName.isNullOrEmpty()) {
            try {
                val appInfo = packageManager.getApplicationInfo(savedPackageName, 0)
                val appName = packageManager.getApplicationLabel(appInfo).toString()
                val isSystemApp = (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                
                selectedApps.clear()
                selectedApps.add(AppInfo(appName, savedPackageName, isSystemApp))
                adapter.notifyDataSetChanged()
                
                // 检查保活服务是否真的在运行
                val isActuallyRunning = isServiceRunning()
                isServiceRunning = isActuallyRunning
                
                if (isActuallyRunning) {
                    currentInterval = savedInterval
                    updateServiceButtonState()
                    startProgressBar()
                }
                
                updateUI()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        
        updateButtonState()
    }
    
    private fun isServiceRunning(): Boolean {
        return try {
            val manager = getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager
            val services = manager.getRunningServices(Integer.MAX_VALUE)
            for (service in services) {
                if (KeepAliveService::class.java.name == service.service.className) {
                    return true
                }
            }
            false
        } catch (e: Exception) {
            false
        }
    }

    private fun clearAutoStartSettings() {
        val prefs = getSharedPreferences("KeepAlivePrefs", MODE_PRIVATE)
        prefs.edit().clear().apply()
    }

    private fun startProgressBar() {
        binding.progressBar.visibility = android.view.View.VISIBLE
        currentTime = 0 // 从0开始
        binding.progressBar.max = currentInterval.toInt()
        binding.progressBar.progress = 0

        progressHandler = Handler(Looper.getMainLooper())
        progressRunnable = object : Runnable {
            override fun run() {
                if (!isServiceRunning) {
                    stopProgressBar()
                    return
                }

                currentTime += 100 // 每次增加100毫秒
                if (currentTime >= currentInterval) {
                    currentTime = 0 // 重置为0
                }
                binding.progressBar.progress = currentTime.toInt()

                progressHandler?.postDelayed(this, 100)
            }
        }
        progressHandler?.post(progressRunnable!!)
    }

    private fun stopProgressBar() {
        progressRunnable?.let { progressHandler?.removeCallbacks(it) }
        progressRunnable = null
        binding.progressBar.visibility = android.view.View.GONE
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        
        when (requestCode) {
            REQUEST_CODE_SELECT_APP -> {
                if (resultCode == RESULT_OK) {
                    val selectedApp = data?.getSerializableExtra(EXTRA_SELECTED_APP) as? AppInfo
                    selectedApp?.let { app ->
                        // 清空之前的应用，添加新选择的应用（替换逻辑）
                        selectedApps.clear()
                        selectedApps.add(app)
                        adapter.notifyDataSetChanged()
                        updateUI()
                    }
                }
            }
            REQUEST_CODE_OVERLAY_PERMISSION -> {
                // 检查悬浮窗权限是否授权成功
                if (canDrawOverlays()) {
                    // 权限授权成功，检查是否还有其他缺失的权限
                    if (checkAndRequestPermissions()) {
                        // 所有权限都已授权，启动保活服务
                        if (isWaitingForPermission) {
                            isWaitingForPermission = false
                            startKeepAliveServiceInternal(pendingInterval)
                        }
                    }
                } else {
                    // 权限授权失败，跳转到应用信息页面
                    openAppInfoPage()
                }
            }
            REQUEST_CODE_BATTERY_OPTIMIZATION -> {
                // 检查电池优化白名单权限是否授权成功
                if (isIgnoringBatteryOptimizations()) {
                    // 权限授权成功，检查是否还有其他缺失的权限
                    if (checkAndRequestPermissions()) {
                        // 所有权限都已授权，启动保活服务
                        if (isWaitingForPermission) {
                            isWaitingForPermission = false
                            startKeepAliveServiceInternal(pendingInterval)
                        }
                    }
                } else {
                    // 权限授权失败，跳转到应用信息页面
                    openAppInfoPage()
                }
            }
        }
    }

    private fun updateUI() {
        if (selectedApps.isNotEmpty()) {
            binding.tvSelectedAppsLabel.visibility = android.view.View.VISIBLE
            binding.rvSelectedApps.visibility = android.view.View.VISIBLE
            // 更新进度条可见性
            if (isServiceRunning) {
                binding.progressBar.visibility = android.view.View.VISIBLE
            }
        } else {
            binding.tvSelectedAppsLabel.visibility = android.view.View.GONE
            binding.rvSelectedApps.visibility = android.view.View.GONE
            binding.progressBar.visibility = android.view.View.GONE
        }
        updateButtonState()
    }

    private fun checkAndRequestPermissions(): Boolean {
        val missingPermissions = mutableListOf<PermissionItem>()

        // 检查悬浮窗权限
        if (!canDrawOverlays()) {
            missingPermissions.add(PermissionItem(getString(R.string.permission_float_window), false))
        }

        // 检查电池优化白名单
        if (!isIgnoringBatteryOptimizations()) {
            missingPermissions.add(PermissionItem(getString(R.string.permission_battery_optimization), false))
        }

        if (missingPermissions.isNotEmpty()) {
            showPermissionDialog(missingPermissions)
            return false
        }

        return true
    }

    private fun canDrawOverlays(): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            android.provider.Settings.canDrawOverlays(this)
        } else {
            true
        }
    }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            val powerManager = getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
            powerManager.isIgnoringBatteryOptimizations(packageName)
        } else {
            true
        }
    }

    private fun showPermissionDialog(missingPermissions: List<PermissionItem>) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_permission_check, null)
        val rvPermissions = dialogView.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.rvPermissions)
        val btnCancel = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnCancel)
        val btnOpen = dialogView.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnOpen)

        // 设置权限列表
        val permissionAdapter = PermissionAdapter(missingPermissions) { permission ->
            // 点击权限项时尝试请求该权限
            requestPermissionByName(permission)
        }
        rvPermissions.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(this)
        rvPermissions.adapter = permissionAdapter

        val dialog = android.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .create()

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        btnOpen.setOnClickListener {
            dialog.dismiss()
            // 按顺序请求所有缺失的权限
            requestMissingPermissions(missingPermissions)
        }

        dialog.show()
    }

    private fun requestMissingPermissions(permissions: List<PermissionItem>) {
        // 依次请求权限
        if (permissions.isNotEmpty()) {
            val firstPermission = permissions[0].name
            requestPermissionByName(firstPermission)
        }
    }

    private fun requestPermissionByName(permissionName: String) {
        when (permissionName) {
            getString(R.string.permission_float_window) -> {
                // 请求悬浮窗权限
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    val intent = Intent(
                        android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        android.net.Uri.parse("package:$packageName")
                    )
                    startActivityForResult(intent, REQUEST_CODE_OVERLAY_PERMISSION)
                } else {
                    openAppInfoPage()
                }
            }
            getString(R.string.permission_battery_optimization) -> {
                // 请求电池优化白名单权限
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                    val intent = Intent(
                        android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        android.net.Uri.parse("package:$packageName")
                    )
                    startActivityForResult(intent, REQUEST_CODE_BATTERY_OPTIMIZATION)
                } else {
                    openAppInfoPage()
                }
            }
        }
    }

    private fun openAppInfoPage() {
        val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = android.net.Uri.parse("package:$packageName")
        }
        startActivity(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        stopProgressBar()
        if (isServiceRunning) {
            stopKeepAliveService()
        }
    }

    companion object {
        private const val REQUEST_CODE_SELECT_APP = 1001
        private const val REQUEST_CODE_OVERLAY_PERMISSION = 1002
        private const val REQUEST_CODE_BATTERY_OPTIMIZATION = 1003
        const val EXTRA_SELECTED_APP = "selected_app"
    }
}