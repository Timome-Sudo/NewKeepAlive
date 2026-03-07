package com.timome.newkeepalive

import android.content.Context
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.timome.newkeepalive.databinding.ItemAppCardBinding
import kotlin.apply

class AppAdapter(
    private val context: Context,
    private val apps: List<AppInfo>,
    private val getIcon: (String) -> Drawable?,
    private val onAppClick: (AppInfo) -> Unit
) : RecyclerView.Adapter<AppAdapter.AppViewHolder>() {

    inner class AppViewHolder(private val binding: ItemAppCardBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(app: AppInfo) {
            binding.apply {
                val icon = getIcon(app.packageName)
                ivAppIcon.setImageDrawable(icon)
                tvAppName.text = app.appName
                tvPackageName.text = context.getString(R.string.package_name, app.packageName)
                tvAppProperty.text = context.getString(
                    R.string.app_property,
                    if (app.isSystemApp) context.getString(R.string.system_app) else context.getString(R.string.user_app)
                )

                // 设置卡片背景色
                val backgroundColor = if (app.isSystemApp) {
                    ContextCompat.getColor(context, R.color.system_app_color)
                } else {
                    ContextCompat.getColor(context, R.color.user_app_color)
                }
                root.setCardBackgroundColor(backgroundColor)

                root.setOnClickListener {
                    onAppClick(app)
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val binding = ItemAppCardBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return AppViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        holder.bind(apps[position])
    }

    override fun getItemCount(): Int = apps.size
}