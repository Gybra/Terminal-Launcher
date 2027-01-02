package com.gybra.terminallauncher.shell.dos

import com.gybra.terminallauncher.command.Command
import com.gybra.terminallauncher.command.CommandGroup
import com.gybra.terminallauncher.command.CommandSummary
import com.gybra.terminallauncher.launcher.BatteryStatus
import com.gybra.terminallauncher.launcher.InstalledApp
import com.gybra.terminallauncher.launcher.AppShortcut
import com.gybra.terminallauncher.shell.DosDrive
import com.gybra.terminallauncher.shell.LauncherLocation
import com.gybra.terminallauncher.shell.PromptCursor
import com.gybra.terminallauncher.shell.PromptOption
import com.gybra.terminallauncher.shell.PromptSymbol
import com.gybra.terminallauncher.shell.SectionLines
import com.gybra.terminallauncher.shell.ShellContext
import com.gybra.terminallauncher.shell.ShellType
import org.junit.Assert.assertEquals
import org.junit.Test

class DosShellProfileTest {
    private val profile = DosShellProfile

    @Test
    fun `offers only the prompt options this shell writes`() {
        assertEquals(
            setOf(PromptOption.DRIVE, PromptOption.PATH),
            profile.promptOptions,
        )
    }

    @Test
    fun `formats DOS prompts for every location`() {
        assertEquals("C:\\HOME>", profile.prompt(contextAt(LauncherLocation.HOME)))
        assertEquals("C:\\APPS>", profile.prompt(contextAt(LauncherLocation.APPS)))
    }

    @Test
    fun `formats DOS paths independently from prompts`() {
        assertEquals("C:\\HOME", profile.formatPath(contextAt(LauncherLocation.HOME)))
        assertEquals("C:\\APPS", profile.formatPath(contextAt(LauncherLocation.APPS)))
    }

    @Test
    fun `formats DOS paths on the chosen drive`() {
        val context = contextAt(LauncherLocation.HOME).copy(dosDrive = DosDrive.D)

        assertEquals("D:\\HOME>", profile.prompt(context))
        assertEquals("D:\\HOME", profile.formatPath(context))
    }

    @Test
    fun `shortens the DOS path to the drive root when the path is hidden`() {
        val context = contextAt(LauncherLocation.APPS).copy(showPath = false)

        assertEquals("C:\\>", profile.prompt(context))
        assertEquals("C:\\", profile.formatPath(context))
    }

    @Test
    fun `ignores the Unix prompt symbol`() {
        val context = contextAt(LauncherLocation.HOME).copy(promptSymbol = PromptSymbol.PERCENT)

        assertEquals("C:\\HOME>", profile.prompt(context))
    }

    @Test
    fun `formats application labels as decorative executables`() {
        val app = InstalledApp(packageName = "org.example.telegram", label = "Telegram")

        assertEquals("TELEGRAM.EXE", profile.formatAppName(app))
    }

    @Test
    fun `formats application lists with a DOS file count`() {
        val apps = listOf(
            InstalledApp(packageName = "org.example.camera", label = "Camera"),
            InstalledApp(packageName = "org.example.telegram", label = "Telegram"),
        )

        assertEquals(
            listOf("CAMERA.EXE", "TELEGRAM.EXE", "", "2 File(s)"),
            profile.formatAppList(apps),
        )
        assertEquals(listOf("", "0 File(s)"), profile.formatAppList(emptyList()))
    }

    @Test
    fun `writes command messages in uppercase`() {
        assertEquals("PINNED MAIL.EXE", profile.formatMessage("pinned mail.exe"))
        assertEquals("", profile.formatMessage(""))
    }

    @Test
    fun `formats help from command metadata with a DOS command count`() {
        val commands = listOf(
            CommandSummary(id = Command.LIST_APPS, group = CommandGroup.APPS, description = "List installed apps"),
            CommandSummary(id = Command.HELP, group = CommandGroup.LAUNCHER, description = "Show available commands"),
            CommandSummary(
                id = Command.PIN,
                group = CommandGroup.HOME,
                description = "Pin an app to Home",
                usage = listOf("<application>"),
            ),
        )

        assertEquals(
            listOf(
                "APPS",
                "DIR       List installed apps",
                "",
                "HOME",
                "PIN       Pin an app to Home",
                "  PIN <APPLICATION>",
                "",
                "LAUNCHER",
                "HELP      Show available commands",
                "",
                "3 Command(s)",
            ),
            profile.formatHelp(commands),
        )
        assertEquals(listOf("", "0 Command(s)"), profile.formatHelp(emptyList()))
    }

    @Test
    fun `writes the cursor as a filled block`() {
        assertEquals(PromptCursor.BLOCK, profile.cursor)
    }

    @Test
    fun `exposes DOS command aliases`() {
        val expectedAliases = mapOf(
            Command.LIST_APPS to "DIR",
            Command.CLEAR to "CLS",
            Command.HELP to "HELP",
            Command.PIN to "PIN",
            Command.UNPIN to "UNPIN",
            Command.SETTINGS to "SETTINGS",
        )

        assertEquals(ShellType.DOS, profile.type)
        expectedAliases.forEach { (command, alias) ->
            assertEquals(alias, profile.aliasFor(command))
            assertEquals(setOf(alias), profile.aliasesFor(command))
        }
    }

    private fun contextAt(location: LauncherLocation): ShellContext = ShellContext(
        username = "ignored",
        hostname = "ignored",
        location = location,
    )

    @Test
    fun `writes a pinned shortcut as a DOS link file`() {
        val shortcut = AppShortcut(
            packageName = "org.example.browser",
            id = "new-tab",
            label = "New Tab",
        )

        assertEquals("NEW TAB.LNK", profile.formatShortcutName(shortcut))
    }

    @Test
    fun `writes the battery part of the status line in upper case`() {
        val battery = BatteryStatus(percentage = 42, charging = true)

        assertEquals("42% CHARGING", profile.formatBattery(battery))
        assertEquals("42%", profile.formatBattery(battery.copy(charging = false)))
    }

    @Test
    fun `writes a command line in upper case, keeping the name as it is`() {
        assertEquals("PIN Mail Archive", profile.formatCommandLine(Command.PIN, name = "Mail Archive"))
        assertEquals(
            "SHORTCUTS UNPIN Mail Inbox",
            profile.formatCommandLine(Command.SHORTCUTS, keyword = "unpin", name = "Mail Inbox"),
        )
    }

    @Test
    fun `writes the welcome lines on an empty Home in upper case`() {
        assertEquals(
            listOf(
                "TYPE AN APP NAME TO LAUNCH",
                "TYPE HELP FOR COMMANDS · SETTINGS TO CUSTOMIZE",
                "TYPE PIN <APP> TO KEEP FAVOURITES ON HOME",
            ),
            profile.formatWelcomeLines(),
        )
    }

    @Test
    fun `invites setting the default home app in upper case`() {
        assertEquals(
            "NOT DEFAULT HOME · TAP OR TYPE HOME TO SET",
            profile.formatDefaultLauncherInvitation(),
        )
    }

    @Test
    fun `writes the review invitation in upper case`() {
        assertEquals(
            com.gybra.terminallauncher.shell.ReviewInvitation(
                message = "RATE TERMINAL LAUNCHER ON PLAY",
                rateLabel = "RATE",
                dismissLabel = "DISMISS",
            ),
            profile.formatReviewInvitation(),
        )
    }

    @Test
    fun `names the pinned section the way DIR names a listed directory`() {
        assertEquals(
            SectionLines(
                above = listOf("Directory of C:\\HOME\\PINNED", ""),
                below = listOf("", "3 File(s)"),
            ),
            profile.formatPinnedSection(contextAt(LauncherLocation.HOME), items = 3),
        )
    }

    @Test
    fun `names the pinned directory on the chosen drive, whatever the prompt shows`() {
        val context = contextAt(LauncherLocation.HOME).copy(dosDrive = DosDrive.D, showPath = false)

        assertEquals(
            listOf("Directory of D:\\HOME\\PINNED", ""),
            profile.formatPinnedSection(context, items = 1).above,
        )
    }

    @Test
    fun `closes what the typed line matched the way DIR closes a listing`() {
        assertEquals(
            SectionLines(below = listOf("", "3 File(s) found")),
            profile.formatSearchSection(matches = 3),
        )
        assertEquals(
            SectionLines(below = listOf("File not found")),
            profile.formatSearchSection(matches = 0),
        )
    }
}
