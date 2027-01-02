package com.gybra.terminallauncher.ui.settings

import com.gybra.terminallauncher.shell.DosDrive
import com.gybra.terminallauncher.shell.PromptSymbol
import com.gybra.terminallauncher.shell.ShellType
import com.gybra.terminallauncher.theme.BadgeSize
import com.gybra.terminallauncher.theme.TerminalTheme

public data class SettingsActions(
    public val selectShell: (ShellType) -> Unit,
    public val selectTheme: (TerminalTheme) -> Unit,
    public val setShowClock: (Boolean) -> Unit,
    public val setShowBattery: (Boolean) -> Unit,
    public val setImmersiveMode: (Boolean) -> Unit,
    public val setDoubleTapToLock: (Boolean) -> Unit,
    public val setUsername: (String) -> Unit,
    public val setHostname: (String) -> Unit,
    public val selectPromptSymbol: (PromptSymbol) -> Unit,
    public val setShowPromptPath: (Boolean) -> Unit,
    public val selectDosDrive: (DosDrive) -> Unit,
    public val setBadgeBackground: (String?) -> Unit = {},
    public val setBadgeText: (String?) -> Unit = {},
    public val setBadgeSize: (BadgeSize) -> Unit = {},
    public val openHomeSettings: () -> Unit = {},
    public val openRateApp: () -> Unit = {},
    public val openGitHub: () -> Unit = {},
    public val openNotificationAccess: () -> Unit = {},
    public val acceptAccessibilityDisclosure: () -> Unit = {},
    public val dismissAccessibilityDisclosure: () -> Unit = {},
)
