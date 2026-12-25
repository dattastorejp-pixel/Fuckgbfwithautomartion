# Android Service and Application Lifecycle Audit

Source reviewed in the original app:
- `MainActivity.java`
- `StartModule.java`
- `AndroidManifest.xml`
- app-level Gradle dependency/configuration declarations
- shared automation library tag `1.1.15` README and root Gradle file

This is a source-level audit of the host application's integration points. The actual MediaProjection and AccessibilityService implementation lives in the external library and still needs exact-tag source inspection.

## 1. Application entry point

Verified:
- `MainActivity` extends React Native's `ReactActivity`.
- It initializes the React Native splash screen.
- It sets the process locale to English to avoid decimal separator parsing issues.
- It checks GitHub-hosted update XML through an app updater.
- It initializes OpenCV through `OpenCVLoader.initDebug()`.
- It returns the JavaScript component name `Granblue Automation Android`.

Migration decision:
- Replace ReactActivity with a standard Android ComponentActivity and Compose root.
- Keep locale-independent numeric parsing in the domain layer; do not globally mutate the device/app locale merely to make automation parsing work.
- Decide on update delivery separately; avoid silently coupling app startup to a third-party update checker.
- Initialize OpenCV behind a tested vision-runtime initializer and expose failure state to diagnostics.

## 2. StartModule responsibilities

Verified:
- `StartModule` is a React Native native module.
- It checks overlay permission and AccessibilityService enablement before allowing automation startup.
- It requests MediaProjection permission using `MediaProjectionManager.createScreenCaptureIntent()`.
- It receives the activity result and starts the library's MediaProjection service with the granted result code and data.
- It sends service status events to JavaScript.
- It registers/unregisters with EventBus to account for a notification-driven stop path.
- It exposes Twitter and Discord connectivity tests.

Migration decision:
- Delete the React Native bridge and model these as typed Kotlin services and observable state.
- Permission UI should report each prerequisite independently: overlay (only if a floating overlay remains), accessibility, and MediaProjection consent.
- Treat MediaProjection consent as user-mediated and session-scoped. Handle denial, revocation, projection stop callbacks, process recreation, and Android-version-specific foreground service requirements.
- The core app should not require overlay permission merely to run automation if a foreground notification and in-app controls can provide a safer alternative.
- Remove Twitter/Discord connectivity checks from the core first release.

## 3. Manifest permissions and components

Verified manifest declarations include:
- `FOREGROUND_SERVICE`
- `SYSTEM_ALERT_WINDOW`
- legacy `WRITE_EXTERNAL_STORAGE` and `READ_EXTERNAL_STORAGE`
- `INTERNET`
- a launcher activity with `singleTask` launch mode
- AccessibilityService declaration protected by `BIND_ACCESSIBILITY_SERVICE`
- MediaProjection foreground service
- BotService
- notification stop receiver in a separate process

The manifest also enables cleartext traffic and declares ML Kit OCR model dependencies.

Migration decision:
- Reassess every permission against the new feature set and current Android platform behavior; do not copy the old manifest wholesale.
- Remove legacy external-storage permissions if app-specific storage and Storage Access Framework cover the actual use cases.
- Disable cleartext traffic by default; permit only narrowly scoped exceptions if a verified integration requires them.
- Use a foreground service type and notification behavior appropriate to the supported Android API levels.
- Prefer a single well-defined stop path and process-safe service state over a remote receiver/event-bus chain.
- Keep AccessibilityService exported/binding flags and metadata aligned with Android requirements and review its user-facing disclosure carefully.
- Keep overlay support optional unless a specific first-release UX requirement proves it necessary.

## 4. Dependency and build observations

The original app-level Gradle file includes:
- React Native runtime and Hermes/JSC selection.
- React Native filesystem.
- shared CV library `1.1.15`.
- Google ML Kit text recognition `18.0.2`.
- Flipper debug tooling and React Native build scripts.

The original app uses compileSdk/targetSdk 31, minSdk 24, versionCode 93, versionName 4.0.11. The root build uses Android Gradle Plugin 7.4.2 and Kotlin Gradle Plugin 1.8.0 (recorded in the initial audit).

Migration decision:
- Start from a clean Kotlin/Compose build without React Native, Flipper, Hermes/JSC, or the legacy filesystem bridge.
- Select current mutually compatible AGP, Gradle, Kotlin, Compose, and Android SDK versions at implementation time.
- Do not pin dependencies to dynamic versions.
- Evaluate OCR independently; ML Kit 18.0.2 is a legacy version and must not be adopted without a current compatibility and accuracy review.
- Keep native OpenCV ABI packaging and application size in mind; test on actual supported device architectures.

## 5. Missing source detail

The host manifest points to `@xml/accessibility_service_config`, but the expected XML file was not found at the initially guessed source path. Its exact resource path and settings remain unverified.

The exact tag `1.1.15` shared-library README describes service capabilities but does not replace a source-level review of:
- MediaProjection lifecycle and callback handling.
- AccessibilityService gesture dispatch, text input, and service reconnect behavior.
- Foreground notification and stop receiver implementation.
- ImageUtils screenshot ownership, image conversion, and OpenCV resource lifecycle.

These remain open Stage 0 audit tasks. No legacy implementation is being copied into the new repository.
