package com.gybra.terminallauncher.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.gybra.terminallauncher.launcher.AppUsage
import com.gybra.terminallauncher.launcher.AppShortcut
import com.gybra.terminallauncher.shell.DosDrive
import com.gybra.terminallauncher.shell.PromptSymbol
import com.gybra.terminallauncher.shell.ShellType
import com.gybra.terminallauncher.theme.BadgeColor
import com.gybra.terminallauncher.theme.BadgeSize
import com.gybra.terminallauncher.theme.TerminalTheme
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

public class DataStorePreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : PreferencesRepository {
    private val defaults = LauncherPreferences()

    override val preferences: Flow<LauncherPreferences> = dataStore.data
        .catch { failure ->
            if (failure is IOException) {
                emit(emptyPreferences())
            } else {
                throw failure
            }
        }
        .map(::mapPreferences)

    override suspend fun setAccessibilityConsent(consent: AccessibilityConsent) {
        dataStore.edit { preferences ->
            preferences[Keys.accessibilityConsent] = consent.name
        }
    }

    override suspend fun setShellType(shellType: ShellType) {
        dataStore.edit { preferences ->
            preferences[Keys.shellType] = shellType.name
        }
    }

    override suspend fun setTerminalTheme(terminalTheme: TerminalTheme) {
        dataStore.edit { preferences ->
            preferences[Keys.terminalTheme] = terminalTheme.name
        }
    }

    override suspend fun setBadgeBackground(color: String?) {
        require(color == null || BadgeColor.isValid(color)) { "Expected #RRGGBB" }
        dataStore.edit { preferences ->
            if (color == null) preferences.remove(Keys.badgeBackground)
            else preferences[Keys.badgeBackground] = color
        }
    }

    override suspend fun setBadgeText(color: String?) {
        require(color == null || BadgeColor.isValid(color)) { "Expected #RRGGBB" }
        dataStore.edit { preferences ->
            if (color == null) preferences.remove(Keys.badgeText)
            else preferences[Keys.badgeText] = color
        }
    }

    override suspend fun setBadgeSize(size: BadgeSize) {
        dataStore.edit { preferences ->
            preferences[Keys.badgeSize] = size.step
        }
    }

    override suspend fun setShowClock(showClock: Boolean) {
        dataStore.edit { preferences ->
            preferences[Keys.showClock] = showClock
        }
    }

    override suspend fun setShowBattery(showBattery: Boolean) {
        dataStore.edit { preferences ->
            preferences[Keys.showBattery] = showBattery
        }
    }

    override suspend fun setImmersiveMode(immersiveMode: Boolean) {
        dataStore.edit { preferences ->
            preferences[Keys.immersiveMode] = immersiveMode
        }
    }

    override suspend fun setUsername(username: String) {
        dataStore.edit { preferences ->
            preferences[Keys.username] = username
        }
    }

    override suspend fun setHostname(hostname: String) {
        dataStore.edit { preferences ->
            preferences[Keys.hostname] = hostname
        }
    }

    override suspend fun setPromptSymbol(promptSymbol: PromptSymbol) {
        dataStore.edit { preferences ->
            preferences[Keys.promptSymbol] = promptSymbol.name
        }
    }

    override suspend fun setShowPromptPath(showPromptPath: Boolean) {
        dataStore.edit { preferences ->
            preferences[Keys.showPromptPath] = showPromptPath
        }
    }

    override suspend fun setDosDrive(dosDrive: DosDrive) {
        dataStore.edit { preferences ->
            preferences[Keys.dosDrive] = dosDrive.name
        }
    }

    override suspend fun pinPackage(packageName: String) {
        require(packageName.isNotBlank()) { "Package name must not be blank" }
        dataStore.edit { preferences ->
            preferences[Keys.pinnedPackages] =
                (preferences[Keys.pinnedPackages] ?: defaults.pinnedPackages) + packageName
        }
    }

    override suspend fun unpinPackage(packageName: String) {
        require(packageName.isNotBlank()) { "Package name must not be blank" }
        dataStore.edit { preferences ->
            preferences[Keys.pinnedPackages] =
                (preferences[Keys.pinnedPackages] ?: defaults.pinnedPackages) - packageName
        }
    }

    override suspend fun pinShortcut(shortcut: AppShortcut) {
        require(shortcut.packageName.isNotBlank()) { "Package name must not be blank" }
        require(shortcut.id.isNotBlank()) { "Shortcut id must not be blank" }
        require(shortcut.label.isNotBlank()) { "Shortcut label must not be blank" }
        dataStore.edit { preferences ->
            val stored = preferences[Keys.pinnedShortcuts] ?: emptySet()
            preferences[Keys.pinnedShortcuts] =
                stored.filterNot { entry -> entry.startsWith(shortcut.storedPrefix()) }.toSet() +
                    shortcut.toStoredEntry()
        }
    }

    override suspend fun unpinShortcut(shortcut: AppShortcut) {
        require(shortcut.packageName.isNotBlank()) { "Package name must not be blank" }
        require(shortcut.id.isNotBlank()) { "Shortcut id must not be blank" }
        dataStore.edit { preferences ->
            val stored = preferences[Keys.pinnedShortcuts] ?: return@edit
            preferences[Keys.pinnedShortcuts] = stored
                .filterNot { entry -> entry.startsWith(shortcut.storedPrefix()) }
                .toSet()
        }
    }

    override suspend fun unpinShortcuts(packageName: String) {
        require(packageName.isNotBlank()) { "Package name must not be blank" }
        dataStore.edit { preferences ->
            val stored = preferences[Keys.pinnedShortcuts] ?: return@edit
            preferences[Keys.pinnedShortcuts] = stored
                .filterNot { entry -> entry.startsWith("$packageName$SHORTCUT_SEPARATOR") }
                .toSet()
        }
    }

    override suspend fun setAlias(name: String, packageName: String) {
        require(name.isNotBlank()) { "Alias name must not be blank" }
        require(packageName.isNotBlank()) { "Package name must not be blank" }
        dataStore.edit { preferences ->
            val stored = preferences[Keys.aliases] ?: emptySet()
            preferences[Keys.aliases] =
                stored.filterNot { entry -> entry.aliasName() == name }.toSet() +
                    "$name$ENTRY_SEPARATOR$packageName"
        }
    }

    override suspend fun recordLaunch(packageName: String, launchedAt: Long) {
        require(packageName.isNotBlank()) { "Package name must not be blank" }
        dataStore.edit { preferences ->
            val stored = preferences[Keys.appUsage]?.toUsage() ?: defaults.usage
            val launched = AppUsage(
                launchCount = (stored[packageName]?.launchCount ?: 0) + 1,
                lastLaunchedAt = launchedAt,
            )
            preferences[Keys.appUsage] = (stored + (packageName to launched)).toStoredEntries()
        }
    }

    override suspend fun dismissReviewPrompt() {
        dataStore.edit { preferences ->
            preferences[Keys.reviewPromptDismissed] = true
        }
    }

    private fun mapPreferences(preferences: Preferences): LauncherPreferences = LauncherPreferences(
        shellType = preferences[Keys.shellType].toEnum(ShellType.entries, defaults.shellType),
        terminalTheme = preferences[Keys.terminalTheme]
            .toEnum(TerminalTheme.entries, defaults.terminalTheme),
        showClock = preferences[Keys.showClock] ?: defaults.showClock,
        showBattery = preferences[Keys.showBattery] ?: defaults.showBattery,
        immersiveMode = preferences[Keys.immersiveMode] ?: defaults.immersiveMode,
        badgeBackground = preferences[Keys.badgeBackground]?.takeIf(BadgeColor::isValid),
        badgeText = preferences[Keys.badgeText]?.takeIf(BadgeColor::isValid),
        badgeSize = BadgeSize.fromStep(preferences[Keys.badgeSize]),
        username = preferences[Keys.username] ?: defaults.username,
        hostname = preferences[Keys.hostname] ?: defaults.hostname,
        promptSymbol = preferences[Keys.promptSymbol]
            .toEnum(PromptSymbol.entries, defaults.promptSymbol),
        showPromptPath = preferences[Keys.showPromptPath] ?: defaults.showPromptPath,
        dosDrive = preferences[Keys.dosDrive].toEnum(DosDrive.entries, defaults.dosDrive),
        pinnedPackages = preferences[Keys.pinnedPackages] ?: defaults.pinnedPackages,
        pinnedShortcuts = preferences[Keys.pinnedShortcuts]?.toShortcuts()
            ?: defaults.pinnedShortcuts,
        aliases = preferences[Keys.aliases]?.toAliases() ?: defaults.aliases,
        usage = preferences[Keys.appUsage]?.toUsage() ?: defaults.usage,
        accessibilityConsent = preferences[Keys.accessibilityConsent]
            .toEnum(AccessibilityConsent.entries, defaults.accessibilityConsent),
        reviewPromptDismissed = preferences[Keys.reviewPromptDismissed]
            ?: defaults.reviewPromptDismissed,
    )

    /**
     * Reads the stored `name=package` entries, dropping anything malformed, and keeps them ordered
     * by name so listings and tests stay deterministic.
     */
    private fun Set<String>.toAliases(): Map<String, String> = sorted()
        .mapNotNull { entry ->
            val name = entry.aliasName()
            val packageName = entry.substringAfterLast(ENTRY_SEPARATOR, missingDelimiterValue = "")
            if (name.isBlank() || packageName.isBlank()) null else name to packageName
        }
        .toMap()

    /**
     * Reads the stored `package=count=timestamp` entries, dropping anything malformed so one
     * unreadable entry never costs the launcher the rest of its ranking history.
     */
    private fun Set<String>.toUsage(): Map<String, AppUsage> = mapNotNull { entry ->
        val fields = entry.split(ENTRY_SEPARATOR)
        if (fields.size != USAGE_FIELD_COUNT) return@mapNotNull null
        val (packageName, launchCount, lastLaunchedAt) = fields
        if (packageName.isBlank()) return@mapNotNull null
        packageName to AppUsage(
            launchCount = launchCount.toIntOrNull() ?: return@mapNotNull null,
            lastLaunchedAt = lastLaunchedAt.toLongOrNull() ?: return@mapNotNull null,
        )
    }.toMap()

    /**
     * Reads the stored shortcut entries, dropping anything malformed. The label keeps whatever
     * follows the second separator, so only a package name or an identifier containing one is
     * unreadable. Shortcuts are ordered the way Home lists them, and never by storage order.
     */
    private fun Set<String>.toShortcuts(): List<AppShortcut> = mapNotNull { entry ->
        val fields = entry.split(SHORTCUT_SEPARATOR, limit = SHORTCUT_FIELD_COUNT)
        if (fields.size != SHORTCUT_FIELD_COUNT) return@mapNotNull null
        val (packageName, id, label) = fields
        if (packageName.isBlank() || id.isBlank() || label.isBlank()) return@mapNotNull null
        AppShortcut(packageName = packageName, id = id, label = label)
    }.sortedWith(
        compareBy(
            { shortcut -> shortcut.label.lowercase(Locale.ROOT) },
            { shortcut -> shortcut.packageName },
            { shortcut -> shortcut.id },
        ),
    )

    private fun AppShortcut.toStoredEntry(): String = storedPrefix() + label

    private fun AppShortcut.storedPrefix(): String =
        "$packageName$SHORTCUT_SEPARATOR$id$SHORTCUT_SEPARATOR"

    private fun Map<String, AppUsage>.toStoredEntries(): Set<String> =
        map { (packageName, usage) ->
            listOf(packageName, usage.launchCount, usage.lastLaunchedAt)
                .joinToString(separator = ENTRY_SEPARATOR.toString())
        }.toSet()

    private fun String.aliasName(): String =
        substringBeforeLast(ENTRY_SEPARATOR, missingDelimiterValue = "")

    /** Reads a stored enum name, falling back to [default] when the stored value is unknown. */
    private fun <T : Enum<T>> String?.toEnum(entries: List<T>, default: T): T =
        entries.firstOrNull { entry -> entry.name == this } ?: default

    private object Keys {
        val accessibilityConsent: Preferences.Key<String> = stringPreferencesKey("accessibility_consent_v1")
        val shellType: Preferences.Key<String> = stringPreferencesKey("shell_type")
        val terminalTheme: Preferences.Key<String> = stringPreferencesKey("terminal_theme")
        val showClock: Preferences.Key<Boolean> = booleanPreferencesKey("show_clock")
        val showBattery: Preferences.Key<Boolean> = booleanPreferencesKey("show_battery")
        val immersiveMode: Preferences.Key<Boolean> = booleanPreferencesKey("immersive_mode")
        val badgeBackground: Preferences.Key<String> = stringPreferencesKey("badge_background")
        val badgeText: Preferences.Key<String> = stringPreferencesKey("badge_text")
        val badgeSize: Preferences.Key<Int> = intPreferencesKey("badge_size")
        val username: Preferences.Key<String> = stringPreferencesKey("username")
        val hostname: Preferences.Key<String> = stringPreferencesKey("hostname")
        val promptSymbol: Preferences.Key<String> = stringPreferencesKey("prompt_symbol")
        val showPromptPath: Preferences.Key<Boolean> = booleanPreferencesKey("show_prompt_path")
        val dosDrive: Preferences.Key<String> = stringPreferencesKey("dos_drive")
        val pinnedPackages: Preferences.Key<Set<String>> = stringSetPreferencesKey("pinned_packages")
        val pinnedShortcuts: Preferences.Key<Set<String>> =
            stringSetPreferencesKey("pinned_shortcuts")
        val aliases: Preferences.Key<Set<String>> = stringSetPreferencesKey("aliases")
        val appUsage: Preferences.Key<Set<String>> = stringSetPreferencesKey("app_usage")
        val reviewPromptDismissed: Preferences.Key<Boolean> =
            booleanPreferencesKey("review_prompt_dismissed")
    }

    private companion object {
        /**
         * Separates the fields of a stored entry. A package name never contains it, so an alias
         * is read back from the last one and keeps names that do.
         */
        const val ENTRY_SEPARATOR = '='

        /** Package name, launch count, and last launch time. */
        const val USAGE_FIELD_COUNT = 3

        /**
         * Separates the fields of a stored shortcut. A shortcut identifier is written by the
         * application that publishes it and often carries an address, so it needs a separator
         * those never contain.
         */
        const val SHORTCUT_SEPARATOR = '\n'

        /** Package name, shortcut identifier, and label. */
        const val SHORTCUT_FIELD_COUNT = 3
    }
}
