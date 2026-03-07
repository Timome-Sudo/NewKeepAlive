package com.timome.newkeepalive

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.timome.newkeepalive.databinding.ActivityAppSelectorBinding
import java.util.concurrent.Executors

class AppSelectorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAppSelectorBinding
    private val appList = mutableListOf<AppInfo>()
    private lateinit var adapter: AppAdapter
    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAppSelectorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }

        setupViews()
        loadApps()
    }

    private fun setupViews() {
        adapter = AppAdapter(this, appList,
            getIcon = { packageName ->
                try {
                    packageManager.getApplicationIcon(packageName)
                } catch (e: Exception) {
                    null
                }
            },
            onAppClick = { app ->
                // 选择应用后返回
                val intent = intent
                intent.putExtra(MainActivity.EXTRA_SELECTED_APP, app)
                setResult(RESULT_OK, intent)
                finish()
            }
        )
        binding.rvApps.apply {
            layoutManager = LinearLayoutManager(this@AppSelectorActivity)
            adapter = this@AppSelectorActivity.adapter
        }
    }

    private fun loadApps() {
        // 显示加载界面
        showLoading(true)

        executor.execute {
            try {
                // 模拟延迟，让用户看到加载状态
                Thread.sleep(500)

                // 获取所有已安装的应用
                val packages = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
                val launchableApps = packages.filter { packageManager.getLaunchIntentForPackage(it.packageName) != null }

                for (appInfo in launchableApps) {
                    val appName = packageManager.getApplicationLabel(appInfo).toString()
                    val packageName = appInfo.packageName
                    val isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0

                    val app = AppInfo(appName, packageName, isSystemApp)
                    appList.add(app)
                }

                handler.post {
                    adapter.notifyDataSetChanged()
                    showLoading(false)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                handler.post {
                    showLoading(false)
                }
            }
        }
    }

    private fun showLoading(show: Boolean) {
        if (show) {
            binding.loadingLayout.visibility = android.view.View.VISIBLE
            binding.rvApps.visibility = android.view.View.GONE
        } else {
            binding.loadingLayout.visibility = android.view.View.GONE
            binding.rvApps.visibility = android.view.View.VISIBLE
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
    }
}