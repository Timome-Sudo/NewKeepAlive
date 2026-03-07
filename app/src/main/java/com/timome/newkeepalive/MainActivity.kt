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

        currentInterval = interval * 1000 // 转换为毫秒
        val packageName = selectedApps[0].packageName

        // 保存开机自启动设置
        saveAutoStartSettings(interval, packageName)

        // 启动服务
        val serviceIntent = Intent(this, KeepAliveService::class.java).apply {
            action = KeepAliveService.ACTION_START
            putExtra(KeepAliveService.EXTRA_INTERVAL, currentInterval)
            putExtra(KeepAliveService.EXTRA_PACKAGE_NAME, packageName)
        }
        startForegroundService(serviceIntent)

        isServiceRunning = true
        updateServiceButtonState()
        startProgressBar()
    }

    private fun stopKeepAliveService() {
        val serviceIntent = Intent(this, KeepAliveService::class.java).apply {
            action = KeepAliveService.ACTION_STOP
        }
        startService(serviceIntent)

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
        isServiceRunning = prefs.getBoolean("service_running", false)
        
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
                
                // 如果服务正在运行，恢复进度条
                if (isServiceRunning) {
                    currentInterval = savedInterval
                    updateServiceButtonState()
                    startProgressBar()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        
        updateUI()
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
        if (requestCode == REQUEST_CODE_SELECT_APP && resultCode == RESULT_OK) {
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

    override fun onDestroy() {
        super.onDestroy()
        stopProgressBar()
        if (isServiceRunning) {
            stopKeepAliveService()
        }
    }

    companion object {
        private const val REQUEST_CODE_SELECT_APP = 1001
        const val EXTRA_SELECTED_APP = "selected_app"
    }
}