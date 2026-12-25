# MediaProjection Capture Design

## Goal

Implement an explicit, user-approved screen-capture session for the native app. This is the first platform service. It must remain independent of the automation/farming engine.

## Platform requirements

- The Activity requests user consent with `MediaProjectionManager.createScreenCaptureIntent()`.
- Only after consent succeeds does the app start the MediaProjection foreground service.
- The service calls `startForeground()` with the `mediaProjection` service type before obtaining the projection.
- Manifest declares `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`, and a non-exported service with `android:foregroundServiceType="mediaProjection"`.
- The service registers `MediaProjection.Callback` before creating its single `VirtualDisplay`.
- `onStop()` releases the virtual display, surface/image reader, frame queue, and service state.
- The service creates only one VirtualDisplay per projection session. Resize uses the existing VirtualDisplay rather than creating a second one.
- Capture waits are bounded. A missing frame returns a timeout result; it must never trigger an unbounded swipe/retry loop.
- Every acquired `Image` is closed. Bitmap ownership is transferred to the consumer, and dropped queued frames are recycled.

Official references:
- MediaProjection guide: https://developer.android.com/media/grow/media-projection
- MediaProjection API: https://developer.android.com/reference/android/media/projection/MediaProjection
- Callback API: https://developer.android.com/reference/android/media/projection/MediaProjection.Callback
- Foreground service types: https://developer.android.com/develop/background-work/services/fgs/service-types

## Service boundary

The service owns:
- MediaProjection token and callback.
- Foreground notification lifecycle.
- ImageReader and VirtualDisplay.
- HandlerThread for frame callbacks.
- A conflated latest-frame channel.
- Explicit capture status broadcasts for the UI.
- A local Binder exposing a bounded suspend function for retrieving a frame.

The service does not:
- Tap, swipe, or otherwise control the game.
- Perform OCR or OpenCV matching.
- Start a farming job.
- Restart capture automatically after permission revocation.
- Reuse a stopped projection token.

## Failure behavior

- User denial: remain idle and explain that screen capture was not granted.
- Missing/invalid permission result: publish a clear error and stop the service.
- Projection stopped by Android/user: release all resources and publish stopped.
- Frame unavailable: return null after a bounded timeout.
- Unexpected service destruction: release all resources; a new session requires a fresh user consent flow.

## First implementation scope

- User-triggered start and stop from the Compose dashboard.
- Foreground service and persistent notification.
- One capture session at a time.
- One frame retrieval API for the future vision engine.
- No accessibility input yet.

## Verification

Build/unit tests can verify compilation and pure state transitions. Physical-device testing is still required to verify consent UI, Android foreground-service behavior, screen rotation/resize, system stop controls, and actual captured frame contents.


## Implementation status — source committed, CI build passed

Implemented:
- `ScreenCaptureService` as a non-exported MediaProjection foreground service.
- Explicit consent request from `MainActivity`.
- Foreground notification with a stop action.
- Android 14+ foreground-service permission and manifest service type.
- One VirtualDisplay per projection session.
- Projection callback registration before VirtualDisplay creation.
- Resize handling using the existing VirtualDisplay and a replacement ImageReader surface.
- Conflated latest-frame channel with dropped-frame Bitmap recycling.
- Bounded `awaitNextFrame(timeoutMillis)` API; consumers own and recycle returned Bitmaps.
- Explicit UI state updates and stale-session handling after process restart.

Build verification:
- Wrapper-based CI run: https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51798650976
- Unit tests passed and debug APK assembled successfully.

Not yet verified:
- User consent flow on a physical Android device.
- Actual pixel correctness and color/stride handling across device vendors.
- Rotation and single-app capture resize behavior on hardware.
- System stop affordance, lock-screen stop, and notification action behavior.
- Long-running memory use and repeated start/stop cycles.

The service is therefore source-implemented and build-verified, not device-verified.


### Lifecycle hardening

A follow-up implementation pass serialized ImageReader frame handling, capture resize, and resource cleanup, and marshalled the MediaProjection stop callback's service/notification teardown onto the main thread. The hardened version also passed wrapper-based CI:

https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51799049380

This still does not replace device testing.
