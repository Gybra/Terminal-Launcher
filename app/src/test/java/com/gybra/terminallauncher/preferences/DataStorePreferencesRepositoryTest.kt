package com.gybra.terminallauncher.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.gybra.terminallauncher.launcher.AppUsage
import com.gybra.terminallauncher.launcher.AppShortcut
import com.gybra.terminallauncher.shell.DosDrive
import com.gybra.terminallauncher.shell.PromptSymbol
import com.gybra.terminallauncher.shell.ShellType
import com.gybra.terminallauncher.theme.TerminalTheme
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataStorePreferencesRepositoryTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `uses documented defaults when preferences are empty`() = runTest {
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore())

        assertEquals(LauncherPreferences(), repository.preferences.first())
    }

    @Test
    fun `persists every launcher preference`() = runTest {
        val storageFile = File(temporaryFolder.root, "launcher.preferences_pb")
        val firstJob = SupervisorJob()
        val firstRepository = fileBackedRepository(
            storageFile = storageFile,
            scope = CoroutineScope(firstJob + Dispatchers.IO),
        )

        storeCustomizedPreferences(firstRepository)
        firstJob.cancelAndJoin()

        val secondJob = SupervisorJob()
        val restoredPreferences = fileBackedRepository(
            storageFile = storageFile,
            scope = CoroutineScope(secondJob + Dispatchers.IO),
        ).preferences.first()
        secondJob.cancelAndJoin()

        assertEquals(
            LauncherPreferences(
                accessibilityConsent = AccessibilityConsent.GRANTED,
                shellType = ShellType.DOS,
                terminalTheme = TerminalTheme.AMBER,
                showClock = false,
                showBattery = false,
                immersiveMode = false,
                username = "oreste",
                hostname = "phone",
                promptSymbol = PromptSymbol.PERCENT,
                showPromptPath = false,
                dosDrive = DosDrive.D,
                pinnedPackages = setOf("org.example.mail"),
                pinnedShortcuts = listOf(NEW_TAB),
                aliases = mapOf("browser" to "org.example.firefox"),
                usage = mapOf(
                    "org.example.mail" to AppUsage(launchCount = 1, lastLaunchedAt = LAUNCHED_AT),
                ),
            ),
            restoredPreferences,
        )
    }

    @Test
    fun `keeps one entry per shortcut and orders pinned shortcuts by label`() = runTest {
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore())

        repository.pinShortcut(NEW_TAB)
        repository.pinShortcut(NEW_TAB.copy(label = "Renamed tab"))
        repository.pinShortcut(NEW_TAB.copy(id = "https://example.com/?a=b", label = "Example"))

        assertEquals(
            listOf(
                NEW_TAB.copy(id = "https://example.com/?a=b", label = "Example"),
                NEW_TAB.copy(label = "Renamed tab"),
            ),
            repository.preferences.first().pinnedShortcuts,
        )
    }

    @Test
    fun `orders shortcuts sharing a label by package and identifier`() = runTest {
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore())

        repository.pinShortcut(NEW_TAB.copy(packageName = "org.example.opera"))
        repository.pinShortcut(NEW_TAB.copy(id = "new-tab-2"))
        repository.pinShortcut(NEW_TAB)

        assertEquals(
            listOf(
                NEW_TAB,
                NEW_TAB.copy(id = "new-tab-2"),
                NEW_TAB.copy(packageName = "org.example.opera"),
            ),
            repository.preferences.first().pinnedShortcuts,
        )
    }

    @Test
    fun `removes one pinned shortcut and keeps the others`() = runTest {
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore())
        val incognito = NEW_TAB.copy(id = "incognito", label = "Incognito tab")

        repository.pinShortcut(NEW_TAB)
        repository.pinShortcut(incognito)
        repository.unpinShortcut(incognito)

        assertEquals(listOf(NEW_TAB), repository.preferences.first().pinnedShortcuts)
    }

    @Test
    fun `removing a shortcut nothing pinned changes nothing`() = runTest {
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore())

        repository.unpinShortcut(NEW_TAB)

        assertEquals(emptyList<AppShortcut>(), repository.preferences.first().pinnedShortcuts)
    }

    @Test
    fun `removes every pinned shortcut of a package`() = runTest {
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore())

        repository.pinShortcut(NEW_TAB)
        repository.pinShortcut(NEW_TAB.copy(id = "incognito", label = "Incognito tab"))
        repository.pinShortcut(NEW_TAB.copy(packageName = "org.example.mail", label = "Inbox"))
        repository.unpinShortcuts("org.example.browser")

        assertEquals(
            listOf(NEW_TAB.copy(packageName = "org.example.mail", label = "Inbox")),
            repository.preferences.first().pinnedShortcuts,
        )
    }

    @Test
    fun `removing shortcuts of a package that pinned none changes nothing`() = runTest {
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore())

        repository.unpinShortcuts("org.example.browser")

        assertEquals(emptyList<AppShortcut>(), repository.preferences.first().pinnedShortcuts)
    }

    @Test
    fun `ignores stored pinned shortcuts that are not readable`() = runTest {
        val storedPreferences = mutablePreferencesOf(
            stringSetPreferencesKey("pinned_shortcuts") to setOf(
                "org.example.browser\nnew-tab\nNew tab",
                "org.example.browser\nmissing-label",
                "\nnew-tab\nOrphan",
                "org.example.browser\n \nOrphan",
                "org.example.browser\nnew-tab\n ",
            ),
        )

        val shortcuts = DataStorePreferencesRepository(FakePreferencesDataStore(storedPreferences))
            .preferences
            .first()
            .pinnedShortcuts

        assertEquals(listOf(NEW_TAB), shortcuts)
    }

    @Test
    fun `refuses to store a shortcut that could not be started again`() {
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore())

        assertThrows(IllegalArgumentException::class.java) {
            runTest { repository.pinShortcut(NEW_TAB.copy(packageName = " ")) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runTest { repository.pinShortcut(NEW_TAB.copy(id = " ")) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runTest { repository.pinShortcut(NEW_TAB.copy(label = " ")) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runTest { repository.unpinShortcuts(" ") }
        }
    }

    @Test
    fun `keeps one package per alias name and orders aliases by name`() = runTest {
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore())

        repository.setAlias(name = "browser", packageName = "org.example.firefox")
        repository.setAlias(name = "mail", packageName = "org.example.mail")
        repository.setAlias(name = "browser", packageName = "org.example.chrome")

        assertEquals(
            listOf("browser" to "org.example.chrome", "mail" to "org.example.mail"),
            repository.preferences.first().aliases.toList(),
        )
    }

    @Test
    fun `keeps alias names that contain the stored separator`() = runTest {
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore())

        repository.setAlias(name = "a=b", packageName = "org.example.firefox")

        assertEquals(
            mapOf("a=b" to "org.example.firefox"),
            repository.preferences.first().aliases,
        )
    }

    @Test
    fun `ignores stored aliases that are not readable`() = runTest {
        val storedPreferences = mutablePreferencesOf(
            stringSetPreferencesKey("aliases") to setOf(
                "browser=org.example.firefox",
                "missing-separator",
                "=org.example.orphan",
                "orphan=",
            ),
        )

        val aliases = DataStorePreferencesRepository(FakePreferencesDataStore(storedPreferences))
            .preferences
            .first()
            .aliases

        assertEquals(mapOf("browser" to "org.example.firefox"), aliases)
    }

    @Test
    fun `refuses to store a blank alias`() {
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore())

        assertThrows(IllegalArgumentException::class.java) {
            runTest { repository.setAlias(name = "  ", packageName = "org.example.firefox") }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runTest { repository.setAlias(name = "browser", packageName = "  ") }
        }
    }

    @Test
    fun `counts every launch and keeps the last launch time`() = runTest {
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore())

        repository.recordLaunch(packageName = "org.example.mail", launchedAt = LAUNCHED_AT)
        repository.recordLaunch(packageName = "org.example.browser", launchedAt = LAUNCHED_AT)
        repository.recordLaunch(packageName = "org.example.mail", launchedAt = RELAUNCHED_AT)

        assertEquals(
            mapOf(
                "org.example.mail" to AppUsage(launchCount = 2, lastLaunchedAt = RELAUNCHED_AT),
                "org.example.browser" to AppUsage(launchCount = 1, lastLaunchedAt = LAUNCHED_AT),
            ),
            repository.preferences.first().usage,
        )
    }

    @Test
    fun `ignores stored application usage that is not readable`() = runTest {
        val storedPreferences = mutablePreferencesOf(
            stringSetPreferencesKey("app_usage") to setOf(
                "org.example.mail=2=1700000000000",
                "org.example.missing-fields",
                "org.example.browser=often=1700000000000",
                "org.example.clock=2=recently",
                "=2=1700000000000",
            ),
        )

        val usage = DataStorePreferencesRepository(FakePreferencesDataStore(storedPreferences))
            .preferences
            .first()
            .usage

        assertEquals(
            mapOf("org.example.mail" to AppUsage(launchCount = 2, lastLaunchedAt = LAUNCHED_AT)),
            usage,
        )
    }

    @Test
    fun `pin and unpin operations are idempotent`() = runTest {
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore())

        repository.unpinPackage("org.example.missing")
        assertEquals(emptySet<String>(), repository.preferences.first().pinnedPackages)

        repository.pinPackage("org.example.mail")
        repository.pinPackage("org.example.mail")
        repository.pinPackage("org.example.browser")
        repository.unpinPackage("org.example.missing")

        assertEquals(
            setOf("org.example.mail", "org.example.browser"),
            repository.preferences.first().pinnedPackages,
        )

        repository.unpinPackage("org.example.mail")
        repository.unpinPackage("org.example.mail")

        assertEquals(
            setOf("org.example.browser"),
            repository.preferences.first().pinnedPackages,
        )
    }

    @Test
    fun `rejects blank package names`() {
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore())

        assertThrows(IllegalArgumentException::class.java) {
            runTest { repository.pinPackage(" ") }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runTest { repository.unpinPackage("") }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runTest { repository.recordLaunch(packageName = " ", launchedAt = LAUNCHED_AT) }
        }
    }

    @Test
    fun `falls back to defaults after a storage read failure`() = runTest {
        val repository = DataStorePreferencesRepository(
            FakePreferencesDataStore(readFailure = IOException("disk unavailable")),
        )

        assertEquals(LauncherPreferences(), repository.preferences.first())
    }

    @Test
    fun `propagates unexpected storage failures`() {
        val repository = DataStorePreferencesRepository(
            FakePreferencesDataStore(readFailure = IllegalStateException("broken contract")),
        )

        assertThrows(IllegalStateException::class.java) {
            runTest { repository.preferences.first() }
        }
    }

    @Test
    fun `round trips every consent choice without changing other preferences`() = runTest {
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore())
        assertEquals(AccessibilityConsent.UNDECIDED, repository.preferences.first().accessibilityConsent)
        repository.pinPackage("org.example.mail")
        for (consent in AccessibilityConsent.entries) {
            repository.setAccessibilityConsent(consent)
            assertEquals(consent, repository.preferences.first().accessibilityConsent)
            assertEquals(setOf("org.example.mail"), repository.preferences.first().pinnedPackages)
        }
    }

    @Test
    fun `unknown persisted consent never grants accessibility actions`() = runTest {
        val stored = mutablePreferencesOf(stringPreferencesKey("accessibility_consent_v1") to "UNKNOWN")
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore(initialPreferences = stored))
        assertEquals(AccessibilityConsent.UNDECIDED, repository.preferences.first().accessibilityConsent)
    }

    @Test
    fun `maps an unknown persisted shell to the default shell`() = runTest {
        val storedPreferences = mutablePreferencesOf(
            stringPreferencesKey("shell_type") to "UNKNOWN",
        )
        val repository = DataStorePreferencesRepository(
            FakePreferencesDataStore(initialPreferences = storedPreferences),
        )

        assertEquals(ShellType.UNIX, repository.preferences.first().shellType)
    }

    @Test
    fun `maps an unknown persisted theme to the default theme`() = runTest {
        val storedPreferences = mutablePreferencesOf(
            stringPreferencesKey("terminal_theme") to "UNKNOWN",
        )
        val repository = DataStorePreferencesRepository(
            FakePreferencesDataStore(initialPreferences = storedPreferences),
        )

        assertEquals(TerminalTheme.SYSTEM, repository.preferences.first().terminalTheme)
    }

    @Test
    fun `maps unknown persisted prompt options to their defaults`() = runTest {
        val storedPreferences = mutablePreferencesOf(
            stringPreferencesKey("prompt_symbol") to "UNKNOWN",
            stringPreferencesKey("dos_drive") to "Z",
        )
        val preferences = DataStorePreferencesRepository(
            FakePreferencesDataStore(initialPreferences = storedPreferences),
        ).preferences.first()

        assertEquals(PromptSymbol.DOLLAR, preferences.promptSymbol)
        assertEquals(DosDrive.C, preferences.dosDrive)
    }

    @Test
    fun `persists review prompt dismissal`() = runTest {
        val repository = DataStorePreferencesRepository(FakePreferencesDataStore())

        assertFalse(repository.preferences.first().reviewPromptDismissed)
        repository.dismissReviewPrompt()
        assertTrue(repository.preferences.first().reviewPromptDismissed)
    }

    private companion object {
        const val LAUNCHED_AT = 1_700_000_000_000L
        const val RELAUNCHED_AT = LAUNCHED_AT + 60_000L

        val NEW_TAB = AppShortcut(
            packageName = "org.example.browser",
            id = "new-tab",
            label = "New tab",
        )
    }

    private suspend fun storeCustomizedPreferences(repository: PreferencesRepository) {
        repository.setAccessibilityConsent(AccessibilityConsent.GRANTED)
        repository.setShellType(ShellType.DOS)
        repository.setTerminalTheme(TerminalTheme.AMBER)
        repository.setShowClock(false)
        repository.setShowBattery(false)
        repository.setImmersiveMode(false)
        repository.setUsername("oreste")
        repository.setHostname("phone")
        repository.setPromptSymbol(PromptSymbol.PERCENT)
        repository.setShowPromptPath(false)
        repository.setDosDrive(DosDrive.D)
        repository.pinPackage("org.example.mail")
        repository.pinShortcut(NEW_TAB)
        repository.setAlias(name = "browser", packageName = "org.example.firefox")
        repository.recordLaunch(packageName = "org.example.mail", launchedAt = LAUNCHED_AT)
    }

    private fun fileBackedRepository(
        storageFile: File,
        scope: CoroutineScope,
    ): DataStorePreferencesRepository = DataStorePreferencesRepository(
        dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { storageFile },
        ),
    )

    private class FakePreferencesDataStore(
        initialPreferences: Preferences = emptyPreferences(),
        readFailure: Throwable? = null,
    ) : DataStore<Preferences> {
        private val storedPreferences = MutableStateFlow(initialPreferences)

        override val data: Flow<Preferences> = readFailure?.let { failure ->
            flow { throw failure }
        } ?: storedPreferences

        override suspend fun updateData(
            transform: suspend (preferences: Preferences) -> Preferences,
        ): Preferences {
            val updatedPreferences = transform(storedPreferences.value)
            storedPreferences.value = updatedPreferences
            return updatedPreferences
        }
    }
}
