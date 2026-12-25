# Legacy Source Audit — Initial Findings

## Scope and evidence

This document records the first source inspection of:

- Original app: https://github.com/steve1316/granblue-automation-android
- Shared CV/automation library: https://github.com/steve1316/android-cv-automation-library

Inspection is based on the repositories' README and directly fetched source/build files on their default branches. This is an initial architecture audit, not a complete line-by-line review. Findings below distinguish verified source facts from migration recommendations.

## 1. Original application architecture

### Verified facts

- The original app describes itself as Kotlin Android code with a React Native UI.
- The README describes MediaProjection for screenshots, OpenCV template matching, and AccessibilityService gestures.
- The application module uses React Native 0.71.1 in package.json.
- The Android app Gradle file depends on `com.github.steve1316:android-cv-automation-library:1.1.15`.
- The app Gradle file also includes Google ML Kit text recognition.
- The inspected Android build configuration uses Android Gradle Plugin 7.4.2, Kotlin Gradle Plugin 1.8.0, minSdk 24, compileSdk 31, targetSdk 31, versionCode 93, and versionName 4.0.11.
- The original README documents Android 7.0+ and FHD/1080p as its normal display expectation, with manual scale adjustments for other resolutions.

Sources:
- Original README: https://github.com/steve1316/granblue-automation-android/blob/main/README.md
- App Gradle: https://github.com/steve1316/granblue-automation-android/blob/main/android/app/build.gradle
- Root Android Gradle: https://github.com/steve1316/granblue-automation-android/blob/main/android/build.gradle
- package.json: https://github.com/steve1316/granblue-automation-android/blob/main/package.json

### Architecture assessment

The legacy `Game` class is a central coordinator but also owns or reaches into many concerns: mode selection, navigation helpers, waits, summon selection/reset, CAPTCHA checks, loot counting, and shared combat/configuration objects. Individual mode classes receive the `Game` instance and call its helpers directly. This makes mode logic convenient to write but tightly couples it to global state and UI automation details.

**Migration decision:** Rebuild orchestration around interfaces and explicit run context. Do not port the monolithic `Game` class as-is. Extract behavior into navigation, capture, vision, input, combat, farming, and result-processing services.

## 2. Farming mode inventory

The source imports and initializes these 13 mode classes:

1. Quest
2. Special
3. Coop
4. Raid
5. Event
6. Dread Barrage
7. Rise of the Beasts (ROTB)
8. Guild Wars
9. Proving Grounds
10. Xeno Clash
11. Arcarum
12. Arcarum Sandbox
13. Generic

Event Token Drawboxes is selected through the Event mode configuration rather than a separate mode class in the inspected dispatcher.

**Migration decision:** Preserve all 13 as first-release migration targets, but migrate and verify them incrementally. Do not claim support based solely on a settings/menu entry.

## 3. Combat engine

### Verified facts

The inspected `CombatMode` source includes:
- Party wipe detection and different handling for ordinary battles, raids, Guild Wars-like battles, Dread Barrage, and Coop.
- Dialog popup detection.
- Battle-end detection using visual templates such as no-loot, battle-concluded, EXP-gained, and loot-collected screens.
- Raid time-limit exit handling.
- Turn counters and semi-auto/full-auto state.
- Healing item command names and combat-specific state.

**Migration decision:** Preserve the known command behavior and battle-state rules through a typed command model and explicit combat state machine. The interpreter must be separated from image matching and input dispatch. Create compatibility tests from real, documented legacy scripts before changing semantics.

**Still to audit:** Full parser/command grammar, conditional behavior, skill targeting, summon commands, turn semantics, script selection precedence, and failure behavior. This document does not yet certify the full command list.

## 4. Configuration and data

### Verified facts

The inspected `ConfigData` loads many values from Android SharedPreferences, including:
- Farming mode, map, mission, item target, amount, combat script, summons, party/group, and debug mode.
- Twitter API credentials and Discord notification settings.
- Run delays and automation toggles.
- Nightmare script/summon/party configuration.
- Event, Raid, Arcarum, Sandbox, Generic, Xeno Clash, Proving Grounds, Guild Wars, and ROTB settings.
- Numerous per-screen template search adjustment values.
- Tap delay, confidence thresholds, custom scale, and home-screen testing.

The existing storage format includes delimiter-separated strings for some lists/scripts.

**Migration decision:** Replace direct SharedPreferences reads throughout automation code with typed settings models and a repository boundary. Add schema versioning and explicit migration from exported legacy settings where feasible. Never log or commit API tokens. Do not carry Twitter credentials into the new core if Twitter room discovery is removed.

## 5. Computer vision

### Verified facts

The inspected `CustomImageUtils` extends the external library's `ImageUtils`, configures a `buttons/` template folder, adjusts swipe behavior, and uses ML Kit text recognition. It contains per-template calibration/adjustment groups and a `findButton` routine with retry counts, regions, confidence thresholds, scale testing, and screenshot refreshes between attempts.

**Migration decision:** Retain the useful template inventory and calibration concepts. Reimplement the vision boundary so template matching returns structured results (location, confidence, region, scale, frame identity, and timestamp) rather than only a point or null. OCR should be behind an interface and selected after accuracy/performance evaluation on representative screenshots.

**Risk:** The legacy workflow is strongly tied to a 1080p assumption and manually tuned scale/confidence values. Normalized regions and explicit device calibration should replace implicit global coordinate assumptions over time.

## 6. Shared automation library

The current shared library README describes a broader Android automation backend with:
- MediaProjection screenshot capture and screen recording.
- OpenCV template matching.
- Tesseract and ML Kit OCR paths.
- AccessibilityService gestures and text input.
- Floating overlay and service lifecycle management.
- Notifications, persistent logs, settings helpers, and EventBus integration.
- Discord and Twitter integrations.

The current library README identifies version 3.2.6, Java 17, minSdk 24, targetSdk 30, and OpenCV Android SDK 4.12.0. The original application inspected above pins library version 1.1.15, so the current library README must not be assumed to describe the exact API/behavior available to the old app dependency.

The shared library repository contains a GPL-3.0 license. The original app repository's root LICENSE path was not found during this inspection; this is not proof that no other licensing terms or permissions exist.

**Migration decision:** Do not automatically adopt the shared library as a dependency or copy its implementation. First inspect the exact 1.1.15 API and compatibility, and resolve the GPL-3.0 implications for distributing a combined application. Prefer a small, independently designed native core where practical. Obtain appropriate legal guidance/permission if needed before incorporating code with unclear licensing.

## 7. Legacy dependencies and migration decisions

| Component | Initial decision | Reason |
|---|---|---|
| React Native UI | Replace with Jetpack Compose | Confirmed native architecture choice |
| MediaProjection | Retain capability; reimplement lifecycle | Core screenshot requirement |
| AccessibilityService | Retain capability; redesign input boundary | Core gesture requirement |
| OpenCV | Retain and modernize | Existing template-matching workflow |
| ML Kit OCR | Evaluate behind OCR interface | Existing integration; compare current options |
| Legacy `Game` coordinator | Rebuild | Excessive responsibility and coupling |
| Legacy `CombatMode` | Adapt behavior, rebuild engine boundaries | Useful semantics but tightly coupled to Game/vision/input |
| `ConfigData` | Rebuild as typed settings/repository | Large flat settings surface and delimiter-based values |
| Twitter room finder | Exclude from core first release unless user requests it | External integration and credentials burden |
| Discord notifications | Defer | Not required for core farming |
| Template assets | Audit and retain where rights permit | Potentially valuable, but licensing/ownership must be checked |
| Shared CV library v1.1.15 | Audit before use | Current README documents a later version; GPL-3.0 license |

## 8. Outstanding Stage 0 work

- [ ] Inspect full Game lifecycle and run loop, including service startup and shutdown.
- [ ] Audit all 13 farming mode implementations and record mode-specific navigation/finish behavior.
- [ ] Audit complete CombatMode parser and command grammar.
- [ ] Audit MainActivity, StartModule, AndroidManifest, overlay, capture, and accessibility lifecycle.
- [ ] Inspect original template asset inventory and identify dependencies on image names.
- [ ] Inspect exact shared-library v1.1.15 source/API and compare with current library.
- [ ] Review original repository licensing and establish permission/attribution requirements before copying source or assets.
- [ ] Produce a mode-by-mode migration matrix and first implementation target.

## Current status

Stage 0 is active. Initial source/build/configuration/combat/vision inspection is complete enough to establish the architecture decisions above. No legacy application code or assets have been copied into this project. No Android implementation or APK has been produced yet.
