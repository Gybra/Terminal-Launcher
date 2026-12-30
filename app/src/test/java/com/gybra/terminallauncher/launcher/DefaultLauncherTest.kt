package com.gybra.terminallauncher.launcher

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
    fun `reports true when Android resolves Home to this launcher`() {
        val packageManager = packageManagerResolvingTo(LAUNCHER_PACKAGE)

        assertTrue(isDefaultLauncher(packageManager, LAUNCHER_PACKAGE))
    }

    @Test
    fun `reports false when Android resolves Home to another launcher`() {
        val packageManager = packageManagerResolvingTo("com.android.launcher3")

        assertFalse(isDefaultLauncher(packageManager, LAUNCHER_PACKAGE))
    }

    @Test
    fun `reports false when Android has no default Home activity`() {
        val packageManager = packageManagerResolvingTo(null)

        assertFalse(isDefaultLauncher(packageManager, LAUNCHER_PACKAGE))
    }

    private fun packageManagerResolvingTo(resolvedPackage: String?): PackageManager {
        val packageManager: PackageManager = mock()
        val info = resolvedPackage?.let { pkg ->
            ResolveInfo().apply {
                activityInfo = ActivityInfo().apply { packageName = pkg }
            }
        }
        whenever(packageManager.resolveActivity(any<Intent>(), eq(PackageManager.MATCH_DEFAULT_ONLY)))
            .thenReturn(info)
        return packageManager
    }

    private companion object {
        const val LAUNCHER_PACKAGE = "com.gybra.terminallauncher"
    }
}
