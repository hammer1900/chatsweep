package com.cleansweep.whatsapp.diagnostics

import android.content.Context
import android.os.Build

/** Version info from the package manager: the same value the store shows. */
object AppInfo {

    fun version(context: Context): Pair<String, Long> = runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
        (info.versionName ?: "?") to code
    }.getOrDefault("?" to 0L)
}
