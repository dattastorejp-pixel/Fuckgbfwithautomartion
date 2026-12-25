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


## 6. Exact shared-library 1.1.15 implementation findings

The exact `1.1.15` tag source tree was located and the following files were inspected:
- `MediaProjectionService.kt`
- `MyAccessibilityService.kt`
- `BotService.kt`
- `ImageUtils.kt`

### MediaProjectionService

Verified behavior:
- Creates an `ImageReader` at the real display width/height with `RGBA_8888` and a two-image buffer.
- Creates a `VirtualDisplay` and tracks device rotation, releasing/recreating the display on orientation change.
- Converts the latest `ImageReader.acquireLatestImage()` frame into a Bitmap using pixel/row stride and row padding, then closes the acquired Image.
- Starts itself in the foreground with a persistent notification and starts BotService after MediaProjection consent data is received.
- Handles a MediaProjection stop callback by releasing the virtual display, disabling orientation monitoring, stopping BotService, nulling the projection, and posting a React Native EventBus event.
- Uses `START_NOT_STICKY`.

Migration decision:
- Preserve the capability, not this service implementation.
- Implement a serialized capture session with explicit permission grant, foreground-service lifecycle, projection callback, orientation/size changes, frame timestamp, frame ownership, and deterministic cleanup.
- Expose frame-unavailable as a bounded result. Never let a caller spin forever waiting for a frame.
- Keep all capture resources (Image, Bitmap, native Mats) under explicit ownership and release rules.
- Replace the EventBus-to-React-Native status path with typed service state.

### MyAccessibilityService

Verified behavior:
- Keeps a static service instance and checks service availability through running-service enumeration.
- Uses accessibility events to detect EditText nodes and paste a queued string using ACTION_SET_TEXT on Android O+, with clipboard fallback on older Android.
- Dispatches tap, scroll, and swipe gestures.
- Randomizes tap positions using the dimensions of a named template asset, falling back to a 25x25 region if the asset is missing.
- Gesture helpers use blocking coroutine delays via `runBlocking`.

Migration decision:
- Do not use a static service instance as an unchecked global. Expose a bound/observable connection state and fail clearly when disconnected.
- Use asynchronous gesture completion callbacks and return structured dispatch results.
- Do not block a calling thread with `runBlocking` for gesture delays; use cancellable suspending operations.
- Text entry must be an explicit, one-shot request scoped to the intended field. Avoid globally shared mutable `textToPaste`.
- Do not log pasted contents such as raid room codes.
- Keep accessibility actions minimal and clearly disclosed to the user.

### ImageUtils

Verified behavior:
- Uses OpenCV `matchTemplate` with `TM_CCOEFF_NORMED` by default and supports scaled matching and multi-match search.
- Reads confidence/custom-scale/debug settings from SharedPreferences.
- Contains hardcoded device profile checks for 1080p, 720p, and a specific 1600x2560 tablet.
- Obtains screenshots through MediaProjectionService.
- If a screenshot is unavailable, `getBitmaps()` and `getSourceScreenshot()` retry in `while` loops, issuing swipes to try to generate a new frame.
- Includes template image loading, pixel search, wait-for-template-vanish, and Tesseract initialization/OCR support.

Migration decision:
- Keep OpenCV as a candidate CV engine and preserve the useful concepts of confidence thresholds, multi-scale matching, and all-match detection.
- Replace hardcoded device profiles with calibrated frame dimensions and normalized regions.
- Introduce a frame provider contract and a structured detection result.
- Make frame acquisition bounded and cancellable; a missing screenshot must never cause an unbounded swipe/retry loop.
- Add native OpenCV resource cleanup and image ownership tests.
- Evaluate OCR separately; the 1.1.15 library contains Tesseract initialization and OCR, while the host app also directly declares ML Kit 18.0.2. The new app should use one selected OCR provider behind an interface rather than inheriting both paths by default.

### BotService

Verified behavior:
- Owns the legacy floating start/stop overlay.
- Handles touch/drag behavior for the floating control.
- Registers for exception events and routes status/exception notifications through the legacy event bus.
- Includes optional Discord notification handling.

Migration decision:
- The floating overlay is not a core requirement for the first native release. Prefer an in-app control surface plus foreground notification action.
- Keep diagnostics and notification responsibilities separate from job execution.
- Defer Discord notifications.


## 7. New native capture implementation

The new project now contains:
- `capture/ScreenCaptureService.kt`
- `capture/CaptureModels.kt`
- Activity Result consent flow in `MainActivity.kt`
- Compose start/stop capture controls in the dashboard
- Manifest foreground-service permissions and declaration

The service uses a foreground notification, one projection session/VirtualDisplay, callback-driven cleanup, ImageReader RGBA frames, a conflated latest-frame channel, and a bounded suspend frame wait. Dropped frames are recycled; a consumer owns any Bitmap it receives.

The implementation compiled and passed CI unit tests/assembleDebug in run:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51798650976

This verifies build integration only. Device-specific consent, capture correctness, resizing, system stop, and memory behavior remain unverified. Accessibility input has not yet been implemented.


## 8. New native AccessibilityService implementation

The native app now declares `AccessibilityInputService` with `BIND_ACCESSIBILITY_SERVICE` and an XML configuration that enables gestures but explicitly disables accessibility-window-content retrieval.

The implementation:
- Requires the user to enable the service manually in Android Settings.
- Uses a weak-reference registry for the system-bound service.
- Accepts only timestamped input targets.
- Rejects stale (>750 ms), future, or out-of-bounds targets.
- Serializes gestures and rechecks target freshness immediately before dispatch.
- Marshals dispatch to the main thread and returns completed/cancelled/rejected/timed-out results.
- Does not scrape the accessibility tree, paste text, or issue global navigation actions.

The code and 14-test project suite pass CI in:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51799709132

The service is not yet wired to a vision detector or farming mode, and physical-device behavior remains unverified.
