package com.timome.newkeepalive

data class AppInfo(
    val appName: String,
    val packageName: String,
    val isSystemApp: Boolean
) : java.io.Serializable {
    companion object {
        private const val serialVersionUID = 1L
    }
}