# Discreet In-App Review & Settings Store/GitHub Links Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Show a one-time Play In-App Review prompt on Home for engaged default-launcher users (>= 15 launches) and add discreet `Rate terminal launcher` and `Star on github` links in Settings.

**Architecture:** Pin `com.google.android.play:review-ktx:2.0.2` behind `PlayReviewRequester`; add `SystemScreen.RateApp` (with `market://` -> HTTPS fallback) and `SystemScreen.GitHubRepository` to `SystemScreenLauncher`; persist a single `reviewPromptDismissed` boolean in DataStore; format the invitation in `ShellProfile`; wire Home and Settings through `LauncherApp` and `MainActivity`.

**Tech Stack:** Kotlin 2.3, Jetpack Compose, DataStore Preferences, Google Play Review KTX 2.0.2, JUnit 4, Robolectric, Mockito, Kover (100% line coverage).

**Spec:** `docs/superpowers/specs/2027-01-02-in-app-review-design.md`

## Global Constraints

- Single Gradle module, pinned stable dependency (`com.google.android.play:review-ktx:2.0.2`), warnings as errors, 100% Kover line coverage.
- No DOS/Unix branching in Compose; `ShellProfile` formats all invitation copy.
- Named enums for keys, test tags, and labels (`HomeItem`, `SettingsEntry`).
- Function size limits: public/override <= 40, private <= 50, composable <= 60 non-blank body lines.

---

### Task 1: Add `play:review-ktx`, `PlayReviewRequester`, and `SystemScreen` Store/GitHub destinations

**Files:**
- Modify: `app/build.gradle.kts`
- Create: `app/src/main/java/com/gybra/terminallauncher/launcher/PlayReviewRequester.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/launcher/SystemScreen.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/launcher/SystemScreenLauncher.kt`
- Create: `app/src/test/java/com/gybra/terminallauncher/launcher/PlayReviewRequesterTest.kt`
- Modify: `app/src/test/java/com/gybra/terminallauncher/launcher/SystemScreenLauncherTest.kt`

- [ ] **Step 1:** Add `com.google.android.play:review-ktx:2.0.2` to `app/build.gradle.kts`.
- [ ] **Step 2:** Write failing tests for `PlayReviewRequester` (launches review flow on success, ignores failed task) and `SystemScreenLauncher` (`RateApp` opens `market://`, falls back to HTTPS when `market://` throws `ActivityNotFoundException`, handles double failure; `GitHubRepository` opens repository HTTPS URL).
- [ ] **Step 3:** Implement `PlayReviewRequester`, `SystemScreen.RateApp`, `SystemScreen.GitHubRepository`, and `SystemScreenLauncher` fallback.
- [ ] **Step 4:** Verify targeted tests pass and commit.

---

### Task 2: DataStore `reviewPromptDismissed` preference and `ShellProfile.formatReviewInvitation()`

**Files:**
- Modify: `app/src/main/java/com/gybra/terminallauncher/preferences/LauncherPreferences.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/preferences/PreferencesRepository.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/preferences/DataStorePreferencesRepository.kt`
- Create: `app/src/main/java/com/gybra/terminallauncher/shell/ReviewInvitation.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/shell/ShellProfile.kt`
- Modify: `RecordingPreferencesRepository.kt`, `DataStorePreferencesRepositoryTest.kt`, `SettingsViewModelTest.kt`, `UnixShellProfileTest.kt`, `DosShellProfileTest.kt`

- [ ] **Step 1:** Write failing tests for `dismissReviewPrompt()` persistence and `formatReviewInvitation()` on Unix and DOS.
- [ ] **Step 2:** Implement DataStore key/method and `ReviewInvitation` + `formatReviewInvitation()`.
- [ ] **Step 3:** Verify targeted tests pass and commit.

---

### Task 3: HomeViewModel, HomeUiState, HomeItem, HomeScreen, Settings, LauncherApp, and MainActivity wiring

**Files:**
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/home/HomeItem.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/home/HomeUiState.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/home/HomeViewModel.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/home/HomeScreen.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/settings/SettingsEntry.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/settings/SettingsActions.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/settings/SettingsScreen.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/ui/LauncherApp.kt`
- Modify: `app/src/main/java/com/gybra/terminallauncher/MainActivity.kt`
- Modify: `HomeViewModelTest.kt`, `HomeScreenTest.kt`, `SettingsScreenTest.kt`, `LauncherAppTest.kt`

- [ ] **Step 1:** Implement Home review prompt trigger (>= 15 launches, default launcher, not dismissed, blank input), `dismissReviewPrompt()`, Home UI row, Settings `Rate terminal launcher` & `Star on github` links, and `LauncherApp`/`MainActivity` wiring.
- [ ] **Step 2:** Add comprehensive tests covering all thresholds, branches, IOException handling, UI interactions, and `LauncherApp` forwarding.
- [ ] **Step 3:** Run full Gradle gate (`./gradlew testDebugUnitTest koverVerifyDebug lintDebug assembleDebug`), functions-shrinking pass, and required Herdr review pane.
- [ ] **Step 4:** Commit cleanly.
