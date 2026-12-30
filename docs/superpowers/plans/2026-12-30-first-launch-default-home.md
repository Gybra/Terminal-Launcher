# First-launch MOTD and Default Launcher Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Show a three-line shell-formatted MOTD on empty Home and provide a tappable default-Home prompt, `home`/`HOME` command, and Settings row whenever Terminal Launcher is not Android's default Home app.

**Architecture:** Reuse existing boundaries without adding unnecessary abstractions: `isDefaultLauncher(packageManager, packageName)` checks `CATEGORY_HOME` resolution; `SystemScreen.HomeSettings` opens `Settings.ACTION_HOME_SETTINGS` via `SystemScreenLauncher` and `SystemScreenCommand`; `ShellProfile` owns all welcome and default-Home copy; `MainActivity` refreshes default-Home status on `ON_RESUME` into `HomeViewModel` and `SettingsViewModel`.

**Tech Stack:** Kotlin 2.3, Jetpack Compose, Android SDK (min 28, target 37), JUnit 4, Robolectric, Compose UI tests, Kover (100% line coverage).

**Spec:** `docs/superpowers/specs/2026-12-30-first-launch-default-home-design.md`

## Global Constraints

- Single Gradle module, zero new dependencies, warnings as errors, 100% Kover line coverage.
- Compose must not branch on DOS vs Unix; `ShellProfile` formats all copy and aliases.
- Named constants/enums for Compose keys, test tags, and user-facing labels (`HomeItem`, `SettingsEntry`).
- Public boundary declarations require explicit visibility and explicit non-`Unit` return types.
- Function size limits: public/override ≤ 40 non-blank lines, private ≤ 50, composable ≤ 60.

## Review Focus

- Missing or null `resolveActivity` result for `CATEGORY_HOME` (e.g., fresh device or no default chosen yet) must return `false`, never throw.
- `Settings.ACTION_HOME_SETTINGS` missing on a restricted device must be swallowed cleanly by `SystemScreenLauncher` without crashing.
- Default-Home invitation must remain visible when Home already has pinned apps or history, as long as `isDefaultLauncher == false`, and disappear immediately when `refreshDefaultLauncher(true)` fires.
- MOTD lines must disappear when any pinned app, pinned shortcut, history entry, or non-blank prompt input is present.
- Both Unix (`home`, lowercase) and DOS (`HOME`, uppercase) profiles must format MOTD, default-Home invitation, and `help` output consistently.

---

### Task 1: Default launcher detection, `SystemScreen.HomeSettings`, and `Command.HOME_SETTINGS`

**Files:**
- Create: `app/src/main/java/com/gybra/terminallauncher/launcher/DefaultLauncher.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/launcher/SystemScreen.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/launcher/SystemScreenLauncher.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/command/Command.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/command/LauncherCommands.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/shell/unix/UnixShellProfile.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/shell/dos/DosShellProfile.kt`
- Create: `app/src/test/java/com/gybra/terminallauncher/launcher/DefaultLauncherTest.kt`
- Modify: existing tests for `SystemScreenLauncher`, `Command`, `LauncherCommands`, `ShellProfile`

- [ ] **Step 1:** Write failing unit/Robolectric tests for `isDefaultLauncher`, `SystemScreen.HomeSettings`, and `Command.HOME_SETTINGS` (`home` on Unix, `HOME` on DOS).
- [ ] **Step 2:** Run targeted unit tests and confirm failure.
- [ ] **Step 3:** Implement `DefaultLauncher.kt`, `SystemScreen.HomeSettings`, `SystemScreenLauncher` mapping, `Command.HOME_SETTINGS`, `LauncherCommands` registration, and shell aliases.
- [ ] **Step 4:** Re-run targeted unit tests and confirm pass.
- [ ] **Step 5:** Commit logical change.

---

### Task 2: Shell MOTD and default-launcher invitation formatting

**Files:**
- Modify: `app/src/main/java/com/gybra/terminallauncher/shell/ShellProfile.kt`
- Modify: `app/src/test/java/com/gybra/terminallauncher/shell/` tests

- [ ] **Step 1:** Write failing tests verifying `formatWelcomeLines()` and `formatDefaultLauncherInvitation()` on both Unix and DOS profiles.
- [ ] **Step 2:** Run targeted tests and confirm failure.
- [ ] **Step 3:** Replace `formatHelpInvitation()` with `formatWelcomeLines(): List<String>` and add `formatDefaultLauncherInvitation(): String` on `ShellProfile`.
- [ ] **Step 4:** Run targeted tests and confirm pass.
- [ ] **Step 5:** Commit logical change.

---

### Task 3: HomeViewModel, HomeUiState, HomeItem, and HomeScreen wiring

**Files:**
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/home/HomeItem.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/home/HomeUiState.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/home/HomeViewModel.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/home/HomeScreen.kt`
- Modify: `app/src/test/java/com/gybra/terminallauncher/ui/home/` tests

- [ ] **Step 1:** Write failing tests for `HomeViewModel` (`welcomeLines`, `defaultLauncherInvitation`, `refreshDefaultLauncher`) and `HomeScreen` (MOTD rendering, tappable default-Home row, hiding when default).
- [ ] **Step 2:** Run targeted tests and confirm failure.
- [ ] **Step 3:** Update `HomeItem`, `HomeUiState`, `HomeViewModel`, and `HomeScreen` to render `welcomeLines` and tappable `defaultLauncherInvitation`.
- [ ] **Step 4:** Run targeted tests and confirm pass.
- [ ] **Step 5:** Commit logical change.

---

### Task 4: Settings default-launcher row, LauncherApp, and MainActivity ON_RESUME refresh

**Files:**
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/settings/SettingsEntry.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/settings/SettingsUiState.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/settings/SettingsViewModel.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/settings/SettingsActions.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/settings/SettingsRows.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/settings/SettingsScreen.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/LauncherApp.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/MainActivity.kt`
- Modify: `app/src/test/java/com/gybra/terminallauncher/ui/settings/` and `LauncherApp` tests

- [ ] **Step 1:** Write failing tests for `SettingsViewModel.refreshDefaultLauncher`, Settings Home screen row (`active` vs `< android settings` action), and `LauncherApp` forwarding `onOpenHomeSettings`.
- [ ] **Step 2:** Run targeted tests and confirm failure.
- [ ] **Step 3:** Implement Settings row, `LauncherApp` callback wiring, and `MainActivity` `ON_RESUME` refresh.
- [ ] **Step 4:** Run full required Gradle gate: `./gradlew testDebugUnitTest koverVerifyDebug lintDebug assembleDebug`.
- [ ] **Step 5:** Commit logical change.
