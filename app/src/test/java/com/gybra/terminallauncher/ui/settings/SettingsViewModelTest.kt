package com.gybra.terminallauncher.ui.settings

import com.gybra.terminallauncher.MainDispatcherRule
import com.gybra.terminallauncher.launcher.AppShortcut
import com.gybra.terminallauncher.launcher.FakeDeviceLock
import com.gybra.terminallauncher.preferences.AccessibilityConsent
import com.gybra.terminallauncher.preferences.LauncherPreferences
import com.gybra.terminallauncher.preferences.PreferencesRepository
import com.gybra.terminallauncher.shell.DosDrive
import com.gybra.terminallauncher.shell.PromptSymbol
import com.gybra.terminallauncher.shell.ShellType
import com.gybra.terminallauncher.shell.dos.DosShellProfile
import com.gybra.terminallauncher.theme.BadgeSize
import com.gybra.terminallauncher.theme.TerminalTheme
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val deviceLock = FakeDeviceLock()

    @Test
    fun `exposes preferences and reacts to repository updates`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakePreferencesRepository()
        val viewModel = SettingsViewModel(repository, deviceLock)
        advanceUntilIdle()

        repository.emit(
            LauncherPreferences(
                shellType = ShellType.DOS,
                terminalTheme = TerminalTheme.GREEN,
                showClock = false,
                showBattery = false,
                immersiveMode = false,
                username = "oreste",
                hostname = "phone",
                promptSymbol = PromptSymbol.PERCENT,
                showPromptPath = false,
                dosDrive = DosDrive.D,
            ),
        )
        advanceUntilIdle()

        assertEquals(
            SettingsUiState(
                shellProfile = DosShellProfile,
                terminalTheme = TerminalTheme.GREEN,
                showClock = false,
                showBattery = false,
                immersiveMode = false,
                doubleTapToLock = false,
                username = "oreste",
                hostname = "phone",
                promptSymbol = PromptSymbol.PERCENT,
                showPromptPath = false,
                dosDrive = DosDrive.D,
                accessibilityDisclosureVisible = true,
            ),
            viewModel.uiState.value,
        )
    }

    @Test
    fun `badge colors accept opaque hex and restore theme defaults independently`() =
        runTest(mainDispatcherRule.dispatcher) {
            val repository = FakePreferencesRepository()
            val viewModel = SettingsViewModel(repository, deviceLock)
            advanceUntilIdle()
            viewModel.refreshNotificationAccess(true)
            viewModel.setBadgeBackground("red")
            viewModel.setBadgeText("#123456")
            viewModel.setBadgeBackground("#ABCDEF")
            advanceUntilIdle()
            assertEquals(true, viewModel.uiState.value.notificationAccess)
            assertEquals("#ABCDEF", viewModel.uiState.value.badgeBackground)
            assertEquals("#123456", viewModel.uiState.value.badgeText)
            viewModel.setBadgeText(null)
            viewModel.setBadgeSize(BadgeSize.THREE)
            advanceUntilIdle()
            assertEquals(null, viewModel.uiState.value.badgeText)
            assertEquals(BadgeSize.THREE, viewModel.uiState.value.badgeSize)
            viewModel.refreshNotificationAccess(false)
            assertEquals(false, viewModel.uiState.value.notificationAccess)
        }

    @Test
    fun `delegates every setting change to the repository`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakePreferencesRepository()
        val viewModel = SettingsViewModel(repository, deviceLock)

        viewModel.selectShell(ShellType.DOS)
        viewModel.selectTheme(TerminalTheme.AMBER)
        viewModel.setShowClock(false)
        viewModel.setShowBattery(false)
        viewModel.setImmersiveMode(false)
        viewModel.setUsername("oreste")
        viewModel.setHostname("phone")
        viewModel.selectPromptSymbol(PromptSymbol.ARROW)
        viewModel.setShowPromptPath(false)
        viewModel.selectDosDrive(DosDrive.A)
        viewModel.setBadgeSize(BadgeSize.ONE)
        advanceUntilIdle()

        assertEquals(ShellType.DOS, repository.shellType)
        assertEquals(TerminalTheme.AMBER, repository.terminalTheme)
        assertEquals(false, repository.showClock)
        assertEquals(false, repository.showBattery)
        assertEquals(false, repository.immersiveMode)
        assertEquals("oreste", repository.username)
        assertEquals("phone", repository.hostname)
        assertEquals(PromptSymbol.ARROW, repository.promptSymbol)
        assertEquals(false, repository.showPromptPath)
        assertEquals(DosDrive.A, repository.dosDrive)
        assertEquals(BadgeSize.ONE, repository.badgeSize)
    }

    @Test
    fun `requests consent before opening Android accessibility settings`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = SettingsViewModel(FakePreferencesRepository(), deviceLock)
            advanceUntilIdle()

            viewModel.setDoubleTapToLock(true)

            assertEquals(emptyList<String>(), deviceLock.calls)
        }

    @Test
    fun `sends the user to the accessibility service and turns it off`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = SettingsViewModel(FakePreferencesRepository(), deviceLock)
            advanceUntilIdle()

            assertEquals(false, viewModel.uiState.value.doubleTapToLock)
            viewModel.acceptAccessibilityDisclosure()
            advanceUntilIdle()

            assertEquals(listOf("requestEnable"), deviceLock.calls)
            assertEquals(true, viewModel.uiState.value.doubleTapToLock)

            viewModel.setDoubleTapToLock(false)

            assertEquals(listOf("requestEnable", "disable"), deviceLock.calls)
            assertEquals(false, viewModel.uiState.value.doubleTapToLock)
        }

    @Test
    fun `leaves the lock off when the user leaves the service off`() =
        runTest(mainDispatcherRule.dispatcher) {
            val declined = FakeDeviceLock(requestGranted = false)
            val viewModel = SettingsViewModel(FakePreferencesRepository(), declined)
            advanceUntilIdle()

            viewModel.acceptAccessibilityDisclosure()
            advanceUntilIdle()
            viewModel.setDoubleTapToLock(true)

            assertEquals(false, viewModel.uiState.value.doubleTapToLock)
        }

    @Test
    fun `reads the service again when asked to refresh`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = SettingsViewModel(FakePreferencesRepository(), deviceLock)
            advanceUntilIdle()

            viewModel.acceptAccessibilityDisclosure()
            advanceUntilIdle()
            deviceLock.enabled = true
            viewModel.refreshDeviceLock()

            assertEquals(true, viewModel.uiState.value.doubleTapToLock)
        }

    @Test
    fun `keeps an identity usable in a prompt`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakePreferencesRepository()
        val viewModel = SettingsViewModel(repository, deviceLock)

        viewModel.setUsername(" or\teste\n")
        viewModel.setHostname("a very long hostname indeed")
        advanceUntilIdle()

        assertEquals("oreste", viewModel.uiState.value.username)
        assertEquals("averylonghostnam", viewModel.uiState.value.hostname)
        assertEquals("oreste", repository.username)
        assertEquals("averylonghostnam", repository.hostname)
    }

    @Test
    fun `clears an identity made only of unusable characters`() =
        runTest(mainDispatcherRule.dispatcher) {
            val repository = FakePreferencesRepository()
            val viewModel = SettingsViewModel(repository, deviceLock)

            viewModel.setUsername("  \t ")
            advanceUntilIdle()

            assertEquals("", viewModel.uiState.value.username)
            assertEquals("", repository.username)
        }

    @Test
    fun `keeps rapid controlled input updates in order`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakePreferencesRepository()
        val viewModel = SettingsViewModel(repository, deviceLock)

        viewModel.setUsername("o")
        viewModel.setUsername("or")
        viewModel.setUsername("oreste")

        assertEquals("oreste", viewModel.uiState.value.username)

        advanceUntilIdle()

        assertEquals(listOf("o", "or", "oreste"), repository.usernameWrites)
        assertEquals("oreste", viewModel.uiState.value.username)
    }

    @Test
    fun `recovers from storage write failures without crashing`() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakePreferencesRepository(writeFailure = IOException("disk full"))
        val viewModel = SettingsViewModel(repository, deviceLock)

        viewModel.setShowClock(false)
        assertEquals(false, viewModel.uiState.value.showClock)
        advanceUntilIdle()

        assertEquals(true, viewModel.uiState.value.showClock)
        assertEquals(SettingsEntry.STORAGE_ERROR.label, viewModel.uiState.value.storageError)
    }

    @Test
    fun `does not replace a newer edit when failure recovery resumes`() =
        runTest(mainDispatcherRule.dispatcher) {
            val repository = RefreshRacePreferencesRepository()
            val viewModel = SettingsViewModel(repository, deviceLock)
            runCurrent()

            viewModel.setShowClock(false)
            repository.refreshStarted.await()
            viewModel.setUsername("oreste")
            runCurrent()

            repository.releaseRefresh.complete(Unit)
            runCurrent()

            assertEquals("oreste", viewModel.uiState.value.username)

            repository.releaseUsernameWrite.complete(Unit)
            advanceUntilIdle()

            assertEquals("oreste", viewModel.uiState.value.username)
            assertEquals(SettingsEntry.STORAGE_ERROR.label, viewModel.uiState.value.storageError)
        }

    @Test
    fun `refreshes default launcher state and keeps it across preference updates`() =
        runTest(mainDispatcherRule.dispatcher) {
            val repository = FakePreferencesRepository()
            val viewModel = SettingsViewModel(repository, deviceLock)
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.isDefaultLauncher)

            viewModel.refreshDefaultLauncher(isDefault = true)
            assertTrue(viewModel.uiState.value.isDefaultLauncher)

            repository.emit(LauncherPreferences(showClock = false))
            advanceUntilIdle()
            assertTrue(viewModel.uiState.value.isDefaultLauncher)

            viewModel.refreshDefaultLauncher(isDefault = false)
            assertFalse(viewModel.uiState.value.isDefaultLauncher)
        }

    private class FakePreferencesRepository(
        private val writeFailure: IOException? = null,
    ) : PreferencesRepository {
        private val mutablePreferences = MutableStateFlow(LauncherPreferences())
        override val preferences: Flow<LauncherPreferences> = mutablePreferences

        var shellType: ShellType? = null
        var terminalTheme: TerminalTheme? = null
        var showClock: Boolean? = null
        var showBattery: Boolean? = null
        var immersiveMode: Boolean? = null
        var username: String? = null
        var hostname: String? = null
        var promptSymbol: PromptSymbol? = null
        var showPromptPath: Boolean? = null
        var dosDrive: DosDrive? = null
        var badgeSize: BadgeSize? = null
        val usernameWrites = mutableListOf<String>()

        fun emit(preferences: LauncherPreferences) {
            mutablePreferences.value = preferences
        }

        override suspend fun setAccessibilityConsent(consent: AccessibilityConsent) {
            writeFailure?.let { throw it }
            emit(mutablePreferences.value.copy(accessibilityConsent = consent))
        }

        override suspend fun setShellType(shellType: ShellType) {
            writeFailure?.let { throw it }
            this.shellType = shellType
            emit(mutablePreferences.value.copy(shellType = shellType))
        }

        override suspend fun setTerminalTheme(terminalTheme: TerminalTheme) {
            writeFailure?.let { throw it }
            this.terminalTheme = terminalTheme
            emit(mutablePreferences.value.copy(terminalTheme = terminalTheme))
        }

        override suspend fun setBadgeBackground(color: String?) {
            writeFailure?.let { throw it }
            emit(mutablePreferences.value.copy(badgeBackground = color))
        }

        override suspend fun setBadgeText(color: String?) {
            writeFailure?.let { throw it }
            emit(mutablePreferences.value.copy(badgeText = color))
        }

        override suspend fun setBadgeSize(size: BadgeSize) {
            writeFailure?.let { throw it }
            badgeSize = size
            emit(mutablePreferences.value.copy(badgeSize = size))
        }

        override suspend fun setShowClock(showClock: Boolean) {
            writeFailure?.let { throw it }
            this.showClock = showClock
            emit(mutablePreferences.value.copy(showClock = showClock))
        }

        override suspend fun setShowBattery(showBattery: Boolean) {
            writeFailure?.let { throw it }
            this.showBattery = showBattery
            emit(mutablePreferences.value.copy(showBattery = showBattery))
        }

        override suspend fun setImmersiveMode(immersiveMode: Boolean) {
            writeFailure?.let { throw it }
            this.immersiveMode = immersiveMode
            emit(mutablePreferences.value.copy(immersiveMode = immersiveMode))
        }

        override suspend fun setUsername(username: String) {
            writeFailure?.let { throw it }
            this.username = username
            usernameWrites += username
            emit(mutablePreferences.value.copy(username = username))
        }

        override suspend fun setHostname(hostname: String) {
            writeFailure?.let { throw it }
            this.hostname = hostname
            emit(mutablePreferences.value.copy(hostname = hostname))
        }

        override suspend fun setPromptSymbol(promptSymbol: PromptSymbol) {
            writeFailure?.let { throw it }
            this.promptSymbol = promptSymbol
            emit(mutablePreferences.value.copy(promptSymbol = promptSymbol))
        }

        override suspend fun setShowPromptPath(showPromptPath: Boolean) {
            writeFailure?.let { throw it }
            this.showPromptPath = showPromptPath
            emit(mutablePreferences.value.copy(showPromptPath = showPromptPath))
        }

        override suspend fun setDosDrive(dosDrive: DosDrive) {
            writeFailure?.let { throw it }
            this.dosDrive = dosDrive
            emit(mutablePreferences.value.copy(dosDrive = dosDrive))
        }

        override suspend fun pinPackage(packageName: String) = unsupported()

        override suspend fun unpinPackage(packageName: String) = unsupported()

        override suspend fun pinShortcut(shortcut: AppShortcut) = unsupported()

        override suspend fun unpinShortcut(shortcut: AppShortcut) = unsupported()

        override suspend fun unpinShortcuts(packageName: String) = unsupported()

        override suspend fun setAlias(name: String, packageName: String) = unsupported()

        override suspend fun recordLaunch(packageName: String, launchedAt: Long) = unsupported()

        override suspend fun dismissReviewPrompt() = unsupported()

        private fun unsupported(): Nothing = error("Not required by this test")
    }

    private class RefreshRacePreferencesRepository : PreferencesRepository {
        private var preferencesValue = LauncherPreferences()
        private var subscriptions = 0
        val refreshStarted = CompletableDeferred<Unit>()
        val releaseRefresh = CompletableDeferred<Unit>()
        val releaseUsernameWrite = CompletableDeferred<Unit>()

        override val preferences: Flow<LauncherPreferences> = flow {
            subscriptions += 1
            if (subscriptions == 1) {
                emit(preferencesValue)
            } else {
                val snapshot = preferencesValue
                refreshStarted.complete(Unit)
                releaseRefresh.await()
                emit(snapshot)
            }
        }

        override suspend fun setAccessibilityConsent(consent: AccessibilityConsent) = unsupported()

        override suspend fun setShellType(shellType: ShellType) = unsupported()

        override suspend fun setTerminalTheme(terminalTheme: TerminalTheme) = unsupported()

        override suspend fun setBadgeBackground(color: String?) = unsupported()

        override suspend fun setBadgeText(color: String?) = unsupported()

        override suspend fun setBadgeSize(size: BadgeSize) = unsupported()

        override suspend fun setShowClock(showClock: Boolean) {
            throw IOException("disk full")
        }

        override suspend fun setShowBattery(showBattery: Boolean) = unsupported()

        override suspend fun setImmersiveMode(immersiveMode: Boolean) = unsupported()

        override suspend fun setUsername(username: String) {
            releaseUsernameWrite.await()
            preferencesValue = preferencesValue.copy(username = username)
        }

        override suspend fun setHostname(hostname: String) = unsupported()

        override suspend fun setPromptSymbol(promptSymbol: PromptSymbol) = unsupported()

        override suspend fun setShowPromptPath(showPromptPath: Boolean) = unsupported()

        override suspend fun setDosDrive(dosDrive: DosDrive) = unsupported()

        override suspend fun pinPackage(packageName: String) = unsupported()

        override suspend fun unpinPackage(packageName: String) = unsupported()

        override suspend fun pinShortcut(shortcut: AppShortcut) = unsupported()

        override suspend fun unpinShortcut(shortcut: AppShortcut) = unsupported()

        override suspend fun unpinShortcuts(packageName: String) = unsupported()

        override suspend fun setAlias(name: String, packageName: String) = unsupported()

        override suspend fun recordLaunch(packageName: String, launchedAt: Long) = unsupported()

        override suspend fun dismissReviewPrompt() = unsupported()

        private fun unsupported(): Nothing = error("Not required by this test")
    }
}
