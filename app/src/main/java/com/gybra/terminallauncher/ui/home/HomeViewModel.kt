package com.gybra.terminallauncher.ui.home

import androidx.compose.ui.text.TextRange
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gybra.terminallauncher.command.CommandExecutor
import com.gybra.terminallauncher.command.Command
import com.gybra.terminallauncher.command.CommandResult
import com.gybra.terminallauncher.command.ShortcutsCommand
import com.gybra.terminallauncher.command.rejectAppQuery
import com.gybra.terminallauncher.launcher.AppRepository
import com.gybra.terminallauncher.launcher.AppShortcut
import com.gybra.terminallauncher.launcher.AppUsage
import com.gybra.terminallauncher.launcher.BatteryRepository
import com.gybra.terminallauncher.launcher.BatteryStatus
import com.gybra.terminallauncher.launcher.InstalledApp
import com.gybra.terminallauncher.launcher.LauncherClock
import com.gybra.terminallauncher.launcher.PackageMonitor
import com.gybra.terminallauncher.preferences.LauncherPreferences
import com.gybra.terminallauncher.preferences.PreferencesRepository
import com.gybra.terminallauncher.search.AppSearchEngine
import com.gybra.terminallauncher.shell.LauncherLocation
import com.gybra.terminallauncher.shell.ShellContext
import com.gybra.terminallauncher.shell.ShellProfiles
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
public class HomeViewModel(
    private val appRepository: AppRepository,
    private val preferencesRepository: PreferencesRepository,
    private val batteryRepository: BatteryRepository,
    private val launcherClock: LauncherClock,
    private val commandExecutor: CommandExecutor,
    private val packageMonitor: PackageMonitor,
    notificationCounts: Flow<Map<String, Int>> = flowOf(emptyMap()),
) : ViewModel() {
    private val initialPreferences = LauncherPreferences()
    private val promptState = MutableStateFlow(PromptState())
    private val history = MutableStateFlow<List<TerminalEntry>>(emptyList())
    private val heldApplication = MutableStateFlow<HeldApplication?>(null)
    private val defaultLauncher = MutableStateFlow(true)
    private val reviewDismissedLocally = MutableStateFlow(false)
    private val submittedActionRequests = Channel<SubmittedAction>(capacity = Channel.BUFFERED)

    /** Actions the composition root performs after a submitted line, each delivered once. */
    public val submittedActions: Flow<SubmittedAction> = submittedActionRequests.receiveAsFlow()
    private val installedApps: StateFlow<List<InstalledApp>> = appRepository
        .observeInstalledApps()
        .catch { failure ->
            if (failure is SecurityException) {
                emit(emptyList())
            } else {
                throw failure
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = STOP_TIMEOUT_MILLIS),
            initialValue = emptyList(),
        )
    private val preferences: StateFlow<LauncherPreferences> = preferencesRepository.preferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(stopTimeoutMillis = STOP_TIMEOUT_MILLIS),
            initialValue = initialPreferences,
        )

    private val deviceStatus: Flow<DeviceStatus> = combine(
        preferences.flatMapLatest { prefs ->
            if (prefs.showClock) launcherClock.observeTime() else flowOf("")
        },
        preferences.flatMapLatest { prefs ->
            if (prefs.showBattery) batteryRepository.observeStatus() else flowOf(null)
        },
        ::DeviceStatus,
    )

    public val uiState: StateFlow<HomeUiState> = combine(
        combine(
            installedApps,
            preferences,
            deviceStatus,
            promptState,
            history,
            ::createUiState,
        ),
        heldApplication,
        notificationCounts,
        defaultLauncher,
        reviewDismissedLocally,
    ) { state, held, counts, isDefault, dismissedLocally ->
        state.copy(
            holdChoices = choicesFor(held?.app, state),
            holdRowKey = held?.rowKey,
            notificationCounts = counts,
            defaultLauncherInvitation = state.shellProfile
                .formatDefaultLauncherInvitation()
                .takeIf { !isDefault },
            reviewInvitation = state.reviewInvitation.takeIf { isDefault && !dismissedLocally },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = STOP_TIMEOUT_MILLIS),
        initialValue = createUiState(
            installedApps = emptyList(),
            preferences = initialPreferences,
            deviceStatus = DeviceStatus(clockText = "", battery = null),
            prompt = PromptState(),
            history = emptyList(),
        ),
    )

    init {
        unpinRemovedPackages()
    }

    /** Updates whether Android currently resolves Home to this launcher. */
    public fun refreshDefaultLauncher(isDefault: Boolean) {
        defaultLauncher.value = isDefault
    }

    /** Hides the one-time review prompt immediately and persists the dismissal. */
    public fun dismissReviewPrompt() {
        reviewDismissedLocally.value = true
        viewModelScope.launch {
            try {
                preferencesRepository.dismissReviewPrompt()
            } catch (_: IOException) {
                // Keep the prompt hidden for this session even if persistence fails.
            }
        }
    }

    public fun updatePromptValue(value: PromptState) {
        promptState.update { state ->
            if (value.generation != state.generation) {
                state
            } else {
                value.copy(focused = state.focused)
            }
        }
    }

    public fun updatePromptFocus(focused: Boolean) {
        promptState.update { state -> state.copy(focused = focused) }
    }

    /**
     * Clears what is typed, leaving the history alone, so `clear` keeps its meaning. A submitted
     * line clears the prompt, and so does a row that starts something, since the tap answered what
     * was typed the way a submitted line does.
     */
    public fun clearPrompt() {
        dismissChoices()
        promptState.update { state ->
            val generation = if (state.input.isEmpty()) state.generation else state.generation + 1
            state.copy(
                input = "",
                selection = TextRange.Zero,
                composition = null,
                generation = generation,
            )
        }
    }

    /**
     * Offers the commands a long press on [app] can write: pin or unpin, depending on whether Home
     * already keeps it, and uninstall. [rowKey] names the row that was held, so the choices sit
     * under it. Nothing is written until one is chosen.
     */
    public fun offerAppCommands(app: InstalledApp, rowKey: String) {
        heldApplication.value = HeldApplication(app, rowKey)
    }

    /** Writes [choice] at the prompt and dismisses the hold, so Enter is enough. */
    public fun writeChoice(choice: HoldChoice) {
        dismissChoices()
        writeAtPrompt(choice.line)
    }

    /** Dismisses an unanswered hold and leaves the prompt alone. */
    public fun dismissChoices() {
        heldApplication.value = null
    }

    /**
     * Writes at the prompt the shortcuts command a long press on [shortcut] offers, naming the
     * application it belongs to and the shortcut itself. A shortcut whose application is gone
     * leaves the prompt alone, since the command has nothing to name it with.
     */
    public fun writeShortcutCommand(shortcut: AppShortcut) {
        val app = installedApps.value
            .firstOrNull { installed -> installed.packageName == shortcut.packageName }
            ?: return
        val pinned = shortcut in preferences.value.pinnedShortcuts
        writeAtPrompt(
            uiState.value.shellProfile.formatCommandLine(
                command = Command.SHORTCUTS,
                keyword = if (pinned) ShortcutsCommand.UNPIN else ShortcutsCommand.PIN,
                name = "${app.label} ${shortcut.label}",
            ),
        )
    }

    /**
     * Runs the submitted input as a registered command, and otherwise searches it among the
     * installed applications. Every submitted line is consumed the way a terminal consumes it: it
     * joins the terminal history, the prompt is cleared, and an answer is written even when the
     * line named nothing. An empty line is the one exception, since a blank entry would only push
     * printed output out of the capped history.
     */
    public fun submitPrompt() {
        val submittedInput = promptState.value.input
        if (submittedInput.isBlank()) {
            return
        }
        val state = uiState.value
        clearPrompt()
        viewModelScope.launch {
            val result = commandExecutor.execute(
                input = submittedInput,
                shellProfile = state.shellProfile,
                installedApps = installedApps.value,
            )
            when (result) {
                is CommandResult.Output -> recordEntry(submittedInput, output = result.lines)
                is CommandResult.Listing -> recordEntry(
                    input = submittedInput,
                    output = result.lines,
                    apps = result.apps,
                    shortcuts = result.shortcuts,
                )
                CommandResult.ClearHistory -> eraseHistory()
                CommandResult.OpenSettings ->
                    completeSubmission(submittedInput, SubmittedAction.OpenSettings)
                is CommandResult.OpenSystemScreen ->
                    completeSubmission(
                        submittedInput,
                        SubmittedAction.OpenSystemScreen(result.screen),
                    )
                CommandResult.RestartLauncher ->
                    completeSubmission(submittedInput, SubmittedAction.RestartLauncher)
                CommandResult.Search -> launchSubmittedApp(submittedInput, state)
            }
        }
    }

    /**
     * Starts the one application the submitted line names. A line naming none or several is
     * answered the way a command answers an unresolved name, keeping the candidates startable.
     */
    private suspend fun launchSubmittedApp(submittedInput: String, state: HomeUiState) {
        val resolvedApp = aliasedApp(submittedInput)
            ?: AppSearchEngine.unambiguousMatch(state.searchResults)
        if (resolvedApp == null) {
            val rejection = state.shellProfile
                .rejectAppQuery(query = submittedInput, results = state.searchResults)
            recordEntry(submittedInput, output = rejection.lines, apps = rejection.apps)
            return
        }
        recordLaunch(resolvedApp.packageName)
        completeSubmission(submittedInput, SubmittedAction.LaunchApp(resolvedApp))
    }

    private suspend fun recordLaunch(packageName: String) {
        try {
            preferencesRepository.recordLaunch(packageName, launchedAt = launcherClock.now())
        } catch (_: IOException) {
            // A lost launch only costs the application some rank, so it must not stop the launch.
        }
    }

    /**
     * Returns the application named by an alias. Registered commands are resolved before this, so
     * an alias can never take over a command, and an alias left pointing at an application that is
     * no longer installed simply falls back to search.
     */
    private fun aliasedApp(submittedInput: String): InstalledApp? {
        val aliasedPackage = preferences.value.aliases[submittedInput.trim().lowercase(Locale.ROOT)]
            ?: return null

        return installedApps.value.firstOrNull { app -> app.packageName == aliasedPackage }
    }

    private suspend fun completeSubmission(submittedInput: String, action: SubmittedAction) {
        recordEntry(submittedInput, output = emptyList())
        submittedActionRequests.send(action)
    }

    private fun unpinRemovedPackages() {
        viewModelScope.launch {
            packageMonitor.observeChanges()
                .filter { change -> change.removed }
                .collect { change -> unpinQuietly(change.packageName) }
        }
    }

    private suspend fun unpinQuietly(packageName: String) {
        try {
            preferencesRepository.unpinPackage(packageName)
            preferencesRepository.unpinShortcuts(packageName)
        } catch (_: IOException) {
            // Home already hides packages that are not installed, so a failed write only leaves a
            // stale entry in storage.
        }
    }

    private fun recordEntry(
        input: String,
        output: List<String>,
        apps: List<InstalledApp> = emptyList(),
        shortcuts: List<AppShortcut> = emptyList(),
    ) {
        history.update { entries ->
            val entry = TerminalEntry(
                id = (entries.lastOrNull()?.id ?: -1L) + 1L,
                input = input,
                output = output,
                apps = apps,
                shortcuts = shortcuts,
            )
            (entries + entry).takeLast(MAX_HISTORY_ENTRIES)
        }
        clearPrompt()
    }

    private fun choicesFor(held: InstalledApp?, state: HomeUiState): List<HoldChoice> {
        if (held == null) {
            return emptyList()
        }
        val pin = if (state.apps.any { app -> app.packageName == held.packageName }) {
            Command.UNPIN
        } else {
            Command.PIN
        }
        return listOf(pin, Command.UNINSTALL).map { command ->
            HoldChoice(
                label = state.shellProfile.aliasFor(command),
                line = state.shellProfile.formatCommandLine(command, name = held.label),
            )
        }
    }

    private fun writeAtPrompt(line: String) {
        promptState.update { state ->
            state.copy(input = line, selection = TextRange(line.length), composition = null)
        }
    }

    private fun eraseHistory() {
        history.value = emptyList()
        clearPrompt()
    }

    private fun createUiState(
        installedApps: List<InstalledApp>,
        preferences: LauncherPreferences,
        deviceStatus: DeviceStatus,
        prompt: PromptState,
        history: List<TerminalEntry>,
    ): HomeUiState {
        val shellProfile = ShellProfiles.forType(preferences.shellType)
        val pinnedApps = installedApps
            .filter { app -> app.packageName in preferences.pinnedPackages }

        return HomeUiState(
            shellProfile = shellProfile,
            shellContext = preferences.toShellContext(),
            apps = pinnedApps,
            shortcuts = preferences.pinnedShortcuts,
            badgeBackground = preferences.badgeBackground,
            badgeText = preferences.badgeText,
            badgeSize = preferences.badgeSize,
            searchResults = AppSearchEngine.search(
                query = prompt.input,
                apps = installedApps,
                usage = preferences.usage,
                pinnedPackages = preferences.pinnedPackages,
            ),
            history = history,
            welcomeLines = if (
                pinnedApps.isEmpty() &&
                preferences.pinnedShortcuts.isEmpty() &&
                history.isEmpty() &&
                prompt.input.isBlank()
            ) {
                shellProfile.formatWelcomeLines()
            } else {
                emptyList()
            },
            reviewInvitation = shellProfile.formatReviewInvitation().takeIf {
                !preferences.reviewPromptDismissed &&
                    prompt.input.isBlank() &&
                    preferences.usage.values.sumOf(AppUsage::launchCount) >= MIN_LAUNCHES_FOR_REVIEW
            },
            statusClock = deviceStatus.clockText
                .takeIf { preferences.showClock && it.isNotEmpty() },
            statusBattery = deviceStatus.battery
                ?.takeIf { preferences.showBattery }
                ?.let(shellProfile::formatBattery),
            prompt = prompt,
        )
    }

    private fun LauncherPreferences.toShellContext(): ShellContext = ShellContext(
        username = username,
        hostname = hostname,
        location = LauncherLocation.HOME,
        promptSymbol = promptSymbol,
        showPath = showPromptPath,
        dosDrive = dosDrive,
    )

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val MAX_HISTORY_ENTRIES = 20
        const val MIN_LAUNCHES_FOR_REVIEW = 15
    }
}

/** What the device reports about itself, as one value, so Home writes it as a single line. */
private data class DeviceStatus(
    val clockText: String,
    val battery: BatteryStatus?,
)

/** The application a long press is asking about, and the row it was held on. */
private data class HeldApplication(
    val app: InstalledApp,
    val rowKey: String,
)
