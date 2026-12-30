package com.gybra.terminallauncher.launcher

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DefaultLauncherTest {
    @Test
    fun `reports true on Android 10+ when RoleManager holds the Home role`() {
        val context = contextWithRole(available = true, held = true)

        assertTrue(isDefaultLauncher(context))
    }

    @Test
    fun `reports false on Android 10+ when RoleManager does not hold the Home role`() {
        val context = contextWithRole(available = true, held = false)

        assertFalse(isDefaultLauncher(context))
    }

    @Test
    fun `falls back to PackageManager when Home role is unavailable`() {
        val context = contextWithRole(available = false, held = false, resolvedPackage = LAUNCHER_PACKAGE)

        assertTrue(isDefaultLauncher(context))
    }

    @Test
    fun `falls back to PackageManager when RoleManager service is absent`() {
        val context = contextWithPackageManager(resolvedPackage = "com.android.launcher3")

        assertFalse(isDefaultLauncher(context))
    }

    @Test
    @Config(sdk = [28])
    fun `reports true on API 28 when Android resolves Home to this launcher`() {
        val context = contextWithPackageManager(resolvedPackage = LAUNCHER_PACKAGE)

        assertTrue(isDefaultLauncher(context))
    }

    @Test
    @Config(sdk = [28])
    fun `reports false on API 28 when Android has no default Home activity`() {
        val context = contextWithPackageManager(resolvedPackage = null)

        assertFalse(isDefaultLauncher(context))
    }

    private fun contextWithRole(
        available: Boolean,
        held: Boolean,
        resolvedPackage: String? = null,
    ): Context {
        val roleManager: RoleManager = mock()
        whenever(roleManager.isRoleAvailable(RoleManager.ROLE_HOME)).thenReturn(available)
        whenever(roleManager.isRoleHeld(RoleManager.ROLE_HOME)).thenReturn(held)
        return contextWithPackageManager(resolvedPackage).apply {
            whenever(getSystemService(RoleManager::class.java)).thenReturn(roleManager)
        }
    }

    private fun contextWithPackageManager(resolvedPackage: String?): Context {
        val packageManager: PackageManager = mock()
        val info = resolvedPackage?.let { pkg ->
            ResolveInfo().apply {
                activityInfo = ActivityInfo().apply { packageName = pkg }
            }
        }
        whenever(packageManager.resolveActivity(any<Intent>(), eq(PackageManager.MATCH_DEFAULT_ONLY)))
            .thenReturn(info)
        val context: Context = mock()
        whenever(context.packageManager).thenReturn(packageManager)
        whenever(context.packageName).thenReturn(LAUNCHER_PACKAGE)
        return context
    }

    private companion object {
        const val LAUNCHER_PACKAGE = "com.gybra.terminallauncher"
    }
}
