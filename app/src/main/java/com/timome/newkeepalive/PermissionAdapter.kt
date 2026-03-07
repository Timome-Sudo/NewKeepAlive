package com.timome.newkeepalive

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.timome.newkeepalive.databinding.ItemPermissionBinding

data class PermissionItem(
    val name: String,
    val isGranted: Boolean
)

class PermissionAdapter(
    private val permissions: List<PermissionItem>,
    private val onPermissionClick: (String) -> Unit
) : RecyclerView.Adapter<PermissionAdapter.PermissionViewHolder>() {

    inner class PermissionViewHolder(private val binding: ItemPermissionBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(permission: PermissionItem) {
            binding.tvPermissionName.text = permission.name
            binding.cbPermission.isChecked = permission.isGranted
            
            binding.root.setOnClickListener {
                onPermissionClick(permission.name)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PermissionViewHolder {
        val binding = ItemPermissionBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return PermissionViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PermissionViewHolder, position: Int) {
        holder.bind(permissions[position])
    }

    override fun getItemCount(): Int = permissions.size
}