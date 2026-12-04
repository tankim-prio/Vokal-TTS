package io.github.tankimprio.voicestudio.ui

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** The installed app version name, e.g. "0.2.0-debug". */
fun Context.appVersionName(): String {
    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(packageName, 0)
    }
    return info.versionName ?: "?"
}
