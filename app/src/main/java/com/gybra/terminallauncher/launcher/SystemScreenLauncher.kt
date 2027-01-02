package com.gybra.terminallauncher.launcher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.net.toUri

/**
 * Opens the system destinations the launcher knows by name. Each one maps to a documented Android
 * action or fixed project URL, and a device without that destination is left alone rather than
 * crashed.
 */
public class SystemScreenLauncher(
    private val context: Context,
) {
    public fun open(screen: SystemScreen) {
        for (intent in screen.toIntents()) {
            if (startSafely(intent)) {
                return
            }
        }
    }

    private fun startSafely(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        // A device without this destination keeps the prompt working.
        false
    } catch (_: SecurityException) {
        // Android may refuse the destination; refusing is not a crash.
        false
    }

    private fun SystemScreen.toIntents(): List<Intent> = when (this) {
        SystemScreen.AndroidSettings -> listOf(Intent(Settings.ACTION_SETTINGS))
        SystemScreen.WifiSettings -> listOf(Intent(Settings.ACTION_WIFI_SETTINGS))
        SystemScreen.BluetoothSettings -> listOf(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        SystemScreen.HomeSettings -> listOf(Intent(Settings.ACTION_HOME_SETTINGS))
        SystemScreen.RateApp -> listOf(
            Intent(Intent.ACTION_VIEW, "$PLAY_MARKET_URI${context.packageName}".toUri()),
            Intent(Intent.ACTION_VIEW, "$PLAY_WEB_URI${context.packageName}".toUri()),
        )
        SystemScreen.GitHubRepository -> listOf(
            Intent(Intent.ACTION_VIEW, GITHUB_REPOSITORY_URI.toUri()),
        )
        is SystemScreen.ApplicationDetails -> listOf(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageName.toPackageUri()),
        )
        is SystemScreen.Uninstall -> listOf(
            Intent(Intent.ACTION_DELETE, packageName.toPackageUri()),
        )
    }

    private fun String.toPackageUri(): Uri = Uri.fromParts("package", this, null)

    private companion object {
        const val PLAY_MARKET_URI = "market://details?id="
        const val PLAY_WEB_URI = "https://play.google.com/store/apps/details?id="
        const val GITHUB_REPOSITORY_URI = "https://github.com/Gybra/Terminal-Launcher"
    }
}
