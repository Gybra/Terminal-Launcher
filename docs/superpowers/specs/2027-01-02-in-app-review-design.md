# Discreet in-app review prompt and Settings Store/GitHub links — design

## Goal

Encourage engaged users to rate Terminal Launcher on Google Play and star the open-source repository on GitHub without interrupting the terminal workflow or cluttering Home.

## Approaches considered

- **Option A — Pure Play Store link only:** Zero new dependencies, opens Play Store via `market://` intent. Simple, but adds an extra navigation step compared to Play's native in-app rating sheet.
- **Option B — Hybrid: Play In-App Review on Home + direct Store & GitHub links in Settings (chosen):** Uses `com.google.android.play:review-ktx` for a one-time, one-tap native rating prompt on Home for genuinely active users, while keeping Settings links (`rate terminal launcher` and `star on github`) as direct Android intents (matching Google's guideline against using quota-throttled In-App Review on always-available buttons).

## Home experience

- Show a discreet inline review prompt (`ReviewInvitation`: message + `rate` + `dismiss`, formatted by `ShellProfile` in Unix lowercase / DOS uppercase) above the prompt **only when all conditions hold**:
  1. Terminal Launcher is Android's default Home app (`isDefaultLauncher == true`).
  2. Total recorded app launches across `LauncherPreferences.usage` is at least `15`.
  3. The user has not already acted on or dismissed it (`!reviewPromptDismissed`).
  4. The prompt input is blank (hidden while searching so results stay unobstructed).
- Tapping `rate` marks the prompt dismissed in memory and persists `reviewPromptDismissed = true` in DataStore, releases the prompt keyboard, and requests Google Play In-App Review via `PlayReviewRequester`.
- Tapping `dismiss` marks the prompt dismissed in memory and persists `reviewPromptDismissed = true` in DataStore. Once acted on or dismissed, the Home prompt never reappears.
- Both actions are accessible buttons (`Role.Button`, minimum `48dp` height) with named `HomeItem` keys/tags.

## Settings links

- Add two discreet `ActionLine` entries at the bottom of `SettingsScreen` alongside `Privacy policy`:
  - `Rate terminal launcher` → `SystemScreen.RateApp` (`market://details?id=<packageName>` with fallback to `https://play.google.com/store/apps/details?id=<packageName>`).
  - `Star on github` → `SystemScreen.GitHubRepository` (`https://github.com/Gybra/Terminal-Launcher`).

## Boundaries and failure handling

- Pin `com.google.android.play:review-ktx:2.0.2` in `app/build.gradle.kts`.
- Isolate Play In-App Review in `PlayReviewRequester(reviewManager: ReviewManager)` so `MainActivity` passes a callback into `LauncherApp` and unit tests cover both successful and failed `requestReviewFlow` tasks with 100% Kover coverage.
- `SystemScreenLauncher` catches `ActivityNotFoundException` and `SecurityException` for both `RateApp` (falling back from `market://` to HTTPS) and `GitHubRepository`.
- `HomeViewModel.dismissReviewPrompt()` swallows `IOException` from DataStore while still hiding the row locally for the session.

## Out of scope

Custom review dialogs, star-gating/pre-prompts, Play Billing / monetization, F-Droid build flavors, and `README.md` edits (handled in a separate focused docs PR).
