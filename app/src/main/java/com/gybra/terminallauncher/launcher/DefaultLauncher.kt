package com.gybra.terminallauncher.launcher

import android.content.Intent
import android.content.pm.PackageManager

/**
 * Reports whether Android currently resolves the Home intent to [packageName]. Returns `false`
 * when another launcher holds Home or when Android has not chosen a default yet.
 */
public fun isDefaultLauncher(packageManager: PackageManager, packageName: String): Boolean {
    val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val resolved = packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
    return resolved?.activityInfo?.packageName == packageName
}
