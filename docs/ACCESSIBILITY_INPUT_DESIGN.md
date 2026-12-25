# Accessibility Input Design

## Goal

Provide the minimum Android AccessibilityService capability required for user-authorized game input: validated taps and swipes. Screen understanding remains in MediaProjection + vision; the service does not inspect the accessibility view hierarchy.

## Design decisions

- User must manually enable the service through Android Accessibility Settings.
- Manifest service is protected by `BIND_ACCESSIBILITY_SERVICE`.
- XML declares `canPerformGestures=true` and `canRetrieveWindowContent=false`.
- No text entry, clipboard access, global navigation, or accessibility-tree scraping is implemented.
- The app keeps a weak reference to the system-bound service and checks connection at dispatch time.
- Input targets carry the timestamp of the screenshot frame from which they were detected.
- Target timestamps use `SystemClock.elapsedRealtimeNanos()` on both capture and input sides.
- Coordinates are checked against the full display bounds and must be within the screen.
- Targets older than 750 ms are rejected.
- Gestures are serialized through a mutex; target freshness is rechecked after waiting for the mutex.
- Gesture dispatch is marshalled to the main thread.
- Tap and swipe durations are bounded; each dispatch has a timeout and returns a typed result.
- No automatic retry occurs after Android rejects or cancels a gesture.

## Current implementation

Files:
- `input/AccessibilityInputService.kt`
- `input/AccessibilityServiceRegistry.kt`
- `input/InputModels.kt`
- `res/xml/accessibility_service_config.xml`

Dashboard:
- Shows whether the service is connected.
- Opens Android Accessibility Settings.
- Does not automatically enable the service or trigger game input.

Unit tests cover:
- Fresh in-bounds target accepted.
- Stale target rejected.
- Future timestamp rejected.
- Out-of-bounds target rejected.

## Not yet implemented

- No OpenCV detector currently creates InputTarget objects.
- No farming or combat component calls the service.
- No automated UI-tree reading or text input.
- No physical-device gesture tests yet.

The input service is a primitive, not an autonomous game controller. Until vision and the automation coordinator are implemented, it is not wired to farming.


## Build verification — source committed, CI passed

The service, registry, manifest configuration, dashboard settings shortcut, and four target-validation unit tests compiled successfully in:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51799709132

The run passed `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`. This verifies source/build integration only; the service has not yet been enabled or exercised on a physical device.

Important semantic boundary: `InputResult.Completed` means Android completed the gesture dispatch. It does not prove the game registered the tap/swipe. The automation coordinator must verify the expected post-action screen state before proceeding.
