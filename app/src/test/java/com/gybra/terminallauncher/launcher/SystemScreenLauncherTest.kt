package com.gybra.terminallauncher.launcher

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SystemScreenLauncherTest {
    @Test
    fun `opens each fixed destination with its documented action`() {
        assertOpens(SystemScreen.AndroidSettings, Settings.ACTION_SETTINGS)
        assertOpens(SystemScreen.WifiSettings, Settings.ACTION_WIFI_SETTINGS)
        assertOpens(SystemScreen.BluetoothSettings, Settings.ACTION_BLUETOOTH_SETTINGS)
        assertOpens(SystemScreen.HomeSettings, Settings.ACTION_HOME_SETTINGS)
    }

    @Test
    fun `opens the Android details of a package`() {
        val intent = assertOpens(
            screen = SystemScreen.ApplicationDetails("org.example.mail"),
            action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        )

        assertEquals("package:org.example.mail", intent.data.toString())
    }

    @Test
    fun `asks Android to delete a package instead of removing it`() {
        val intent = assertOpens(
            screen = SystemScreen.Uninstall("org.example.mail"),
            action = Intent.ACTION_DELETE,
        )

        assertEquals("package:org.example.mail", intent.data.toString())
    }

    @Test
    fun `asks Android for permission to request a package delete`() {
        val context = RuntimeEnvironment.getApplication()
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )

        assertTrue(
            info.requestedPermissions.orEmpty().asList().contains(
                Manifest.permission.REQUEST_DELETE_PACKAGES,
            ),
        )
    }

    @Test
    fun `keeps working on a device without the destination`() {
        val context: Context = mock()
        doThrow(ActivityNotFoundException()).whenever(context).startActivity(any())

        SystemScreenLauncher(context).open(SystemScreen.BluetoothSettings)
    }

    @Test
    fun `keeps working when Android denies the destination`() {
        val context: Context = mock()
        doThrow(SecurityException()).whenever(context).startActivity(any())

        SystemScreenLauncher(context).open(SystemScreen.WifiSettings)
    }

    @Test
    fun `opens the Play Store listing for this package when rating the app`() {
        val context: Context = mock()
        whenever(context.packageName).thenReturn("com.gybra.terminallauncher")

        SystemScreenLauncher(context).open(SystemScreen.RateApp)

        val intent = argumentCaptor<Intent>()
        verify(context).startActivity(intent.capture())
        assertEquals(Intent.ACTION_VIEW, intent.firstValue.action)
        assertEquals("market://details?id=com.gybra.terminallauncher", intent.firstValue.data.toString())
    }

    @Test
    fun `falls back to the web Play Store page when no market app handles RateApp`() {
        val context: Context = mock()
        whenever(context.packageName).thenReturn("com.gybra.terminallauncher")
        var attempts = 0
        whenever(context.startActivity(any())).thenAnswer {
            attempts += 1
            if (attempts == 1) throw ActivityNotFoundException()
            Unit
        }

        SystemScreenLauncher(context).open(SystemScreen.RateApp)

        val intents = argumentCaptor<Intent>()
        verify(context, times(2)).startActivity(intents.capture())
        assertEquals("market://details?id=com.gybra.terminallauncher", intents.firstValue.data.toString())
        assertEquals(
            "https://play.google.com/store/apps/details?id=com.gybra.terminallauncher",
            intents.secondValue.data.toString(),
        )
    }

    @Test
    fun `opens the public GitHub repository page`() {
        val intent = assertOpens(
            screen = SystemScreen.GitHubRepository,
            action = Intent.ACTION_VIEW,
        )

        assertEquals("https://github.com/Gybra/Terminal-Launcher", intent.data.toString())
    }

    private fun assertOpens(screen: SystemScreen, action: String): Intent {
        val context: Context = mock()

        SystemScreenLauncher(context).open(screen)

        val intent = argumentCaptor<Intent>()
        verify(context).startActivity(intent.capture())
        assertEquals(action, intent.firstValue.action)
        assertEquals(
            Intent.FLAG_ACTIVITY_NEW_TASK,
            intent.firstValue.flags and Intent.FLAG_ACTIVITY_NEW_TASK,
        )

        return intent.firstValue
    }
}
