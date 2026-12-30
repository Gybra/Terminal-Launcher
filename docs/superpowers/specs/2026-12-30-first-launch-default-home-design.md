# First-launch MOTD and default launcher prompt — design

## Goal

Help new users understand Terminal Launcher in their first seconds and set it as Android's default Home app without leaving the terminal metaphor. Today an empty Home shows a single `help` hint and offers no in-app path to Android's default Home settings, so users who press the Home button return to their previous launcher and often never come back.

## Approaches considered

- **Option A — Inline terminal MOTD + tappable default-Home line (chosen):** Print three concise shell-formatted welcome lines when Home is empty, plus a single tappable line whenever Terminal Launcher is not Android's default Home app. Also expose a registered `home`/`HOME` command and a row in Settings → Home screen. Zero modals, zero multi-step wizards, 100% consistent with `ShellProfile`.
- **Option B — Multi-step onboarding wizard:** Guide shell, theme, and default Home before showing the prompt. Clearer for non-technical users, but breaks "Android reduced to a prompt" and adds screens outside the core metaphor.
- **Option C — Default-Home prompt only:** Skip welcome lines and show only the default-Home action. Leaves brand-new users with an empty screen and no cue on how to launch or pin apps.

## Home experience

- **Empty-Home MOTD:** When Home has no pinned apps, no pinned shortcuts, no command history, and an empty prompt, display three shell-formatted lines from `ShellProfile.formatWelcomeLines()`:
  1. how to launch an app (`type an app name to launch`)
  2. how to explore and customize (`type <help> for commands · <settings> to customize`)
  3. how to pin favourites (`type <pin> <app> to keep favourites on home`)
  All lines follow the active shell's casing and command aliases (Unix lowercase, DOS uppercase) with no DOS/Unix branching in Compose. Once the user pins an item, runs a command, or starts typing, the MOTD disappears just like the previous `help` invitation.
- **Default-Home invitation:** Whenever Terminal Launcher is not Android's default Home app, show a single tappable row (`HomeItem.DEFAULT_LAUNCHER_INVITATION`, minimum 48dp touch target, button semantics) formatted by `ShellProfile.formatDefaultLauncherInvitation()`: `not default home · tap or type <home> to set`. Tapping it opens Android's Home settings (`Settings.ACTION_HOME_SETTINGS`). As soon as Terminal Launcher becomes the default Home app, the row disappears on `ON_RESUME`.

## Command and Settings

- Register `Command.HOME_SETTINGS` in `CommandGroup.SYSTEM` with primary aliases `home` (Unix) and `HOME` (DOS), mapping to `SystemScreen.HomeSettings` (`Settings.ACTION_HOME_SETTINGS`) through the existing `SystemScreenCommand` and `SystemScreenLauncher`.
- In Settings → Home screen, add a `Default launcher` row matching the existing `Notification access` pattern: displays `active` when Terminal Launcher is the default Home app, or a tappable `< android settings` action opening `SystemScreen.HomeSettings` when it is not.

## Android boundary and failure handling

- Detect default-Home state through a small helper `isDefaultLauncher(packageManager, packageName)` querying `Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)` with `PackageManager.MATCH_DEFAULT_ONLY`. This requires no extra permissions and works across API 28–37.
- Refresh default-Home state in `MainActivity`'s `Lifecycle.Event.ON_RESUME` hook alongside device lock and notification access, forwarding the boolean to both `HomeViewModel` and `SettingsViewModel`.
- `SystemScreenLauncher` already catches `ActivityNotFoundException` and `SecurityException`, so missing Android Home settings never crash the launcher.

## Out of scope

Play Store in-app review prompts, onboarding modals/wizards, `RoleManager` activity-result plumbing, and any monetization or analytics changes.
