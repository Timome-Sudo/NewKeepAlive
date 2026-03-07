package com.timome.newkeepalive

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.widget.ArrayAdapter
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.timome.newkeepalive.databinding.ActivityAppSelectorBinding
import java.util.concurrent.Executors

class AppSelectorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAppSelectorBinding
    private val appList = mutableListOf<AppInfo>()
    private val filteredAppList = mutableListOf<AppInfo>()
    private lateinit var adapter: AppAdapter
    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private var currentFilter = "全部"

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
        // 设置筛选类型下拉框
        val filterOptions = listOf(getString(R.string.filter_all), getString(R.string.filter_system), getString(R.string.filter_user))
        val filterAdapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, filterOptions)
        binding.actvFilter.setAdapter(filterAdapter)
        binding.actvFilter.setText(filterOptions[0], false) // 默认选择"全部"

        binding.actvFilter.setOnItemClickListener { _, _, position, _ ->
            currentFilter = filterOptions[position]
            filterApps()
        }

        // 设置搜索框
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                filterApps()
            }
        })

        adapter = AppAdapter(this, filteredAppList,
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
                    filterApps()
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

    private fun filterApps() {
        val searchText = binding.etSearch.text.toString().lowercase()
        
        filteredAppList.clear()
        
        for (app in appList) {
            // 筛选类型
            val typeMatch = when (currentFilter) {
                getString(R.string.filter_system) -> app.isSystemApp
                getString(R.string.filter_user) -> !app.isSystemApp
                else -> true
            }
            
            // 搜索文本
            val textMatch = app.appName.lowercase().contains(searchText) ||
                           app.packageName.lowercase().contains(searchText)
            
            if (typeMatch && textMatch) {
                filteredAppList.add(app)
            }
        }
        
        adapter.notifyDataSetChanged()
    }

    private fun showLoading(show: Boolean) {
        if (show) {
            binding.loadingLayout.visibility = android.view.View.VISIBLE
            binding.contentLayout.visibility = android.view.View.GONE
        } else {
            binding.loadingLayout.visibility = android.view.View.GONE
            binding.contentLayout.visibility = android.view.View.VISIBLE
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
    }
}