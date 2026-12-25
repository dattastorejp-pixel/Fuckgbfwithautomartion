# OpenCV Vision Design

## Dependency decision

Use the official Maven Central Android AAR:
- Coordinate: `org.opencv:opencv:5.1.0`
- License reported by Maven Central: Apache-2.0
- Initialize with `OpenCVLoader.initLocal()`; the old OpenCV Manager/async loader path is not used.

References:
- OpenCV Android usage models: https://opencv.org/opencv4android-usage-models/
- OpenCV Maven Central artifact: https://central.sonatype.com/artifact/org.opencv/opencv/5.1.0
- OpenCV 5.1.0 release notes: https://github.com/opencv/opencv/wiki/OpenCV-Change-Logs
- OpenCV 5.1.0 release: https://github.com/opencv/opencv/releases/tag/5.1.0

The dependency is pinned. Do not use a dynamic version.

## Current implementation

Files:
- `vision/OpenCvRuntime.kt`
- `vision/OpenCvVisionEngine.kt`
- `vision/VisionModels.kt`
- `GranblueAutomationApplication.kt`

The first engine supports:
- Bitmap-to-Mat conversion.
- RGBA-to-grayscale preprocessing.
- Full-frame or bounded search-region matching.
- Multi-scale template matching with `TM_CCOEFF_NORMED`.
- Best-match confidence and scale output.
- Frame timestamp, dimensions, and rotation propagation into an InputTarget.
- Explicit release of every Mat/submat/resized template/response matrix.

The initial confidence threshold (0.85) and scale factors (0.90, 0.95, 1.0, 1.05, 1.10) are provisional. They must be tuned with representative, permission-cleared game screenshots and should be configurable per template.

## Safety and correctness

- A match is only a candidate, not proof of the game state.
- The input service revalidates timestamp freshness, screen dimensions, and display rotation immediately before dispatch.
- A future automation coordinator must verify the expected post-action screen state before proceeding.
- No legacy template assets have been copied. Template provenance and rights must be resolved before any upstream images are shipped.
- No automatic template learning or confidence auto-tuning is enabled.

## Native library and APK size gate

OpenCV's official Android AAR bundles native libraries and materially increases APK output size. CI now:
- Builds ABI-split debug APKs for arm64-v8a, armeabi-v7a, and x86_64.
- Runs `zipalign -c -P 16` on every produced APK.
- Checks ELF LOAD segment alignment for the 64-bit arm64-v8a and x86_64 libraries; both checks passed.

Before release, still:
- Measure each APK's installed/download size and decide whether all three ABIs are required.
- Test native initialization and Mat operations on physical hardware and a 16 KB page-size device/emulator.

## CI verification — 2026-12-25

Run: https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51801494665

Source commit: `cd67d75e022f76589758e622f59213f8217ce113`

- `./gradlew testDebugUnitTest`: passed.
- `./gradlew assembleDebug`: passed with OpenCV 5.1.0.
- APK zip alignment check: passed.
- 16 KB ELF LOAD alignment checks: passed for arm64-v8a and x86_64.
- Debug APK artifact ID: `17853844839`.

The CI build proves dependency resolution, Kotlin compilation, packaging, and static alignment checks. It does not execute OpenCV native initialization or template matching.

## Current status

The dependency, runtime initialization, matcher, and geometry/result models are in source and compile in CI. OpenCV native initialization and actual matching remain unverified on a device or emulator.


## Frame processing pipeline

`vision/VisionPipeline.kt` now coordinates one latest-frame source with:
1. Generic control template matching.
2. Latin/Japanese OCR.
3. A metadata-rich observation callback.

The pipeline:
- Uses the capture service's suspendable frame-source contract.
- Assumes a conflated/latest-frame source rather than queueing every screenshot.
- Applies a minimum processing interval.
- Recycles every received frame Bitmap in a `finally` block after recognition.
- Closes the OCR recognizers when the pipeline coroutine ends.
- Emits observations only; it has no input-service dependency and cannot tap the game.

The pipeline is not yet started/stopped by the Android service lifecycle or dashboard. The application still needs a coordinator that owns capture binding, pipeline coroutine scope, template loading, and safe shutdown.


## Verified visual action primitive

`vision/VerifiedVisualActionExecutor.kt` now provides a generic one-tap workflow:
1. Match a target template on a fresh captured frame.
2. Convert the match center into a timestamped InputTarget.
3. Ask the AccessibilityService to dispatch the tap.
4. Wait for a newer screenshot.
5. Match an expected postcondition template before returning Verified.

The executor returns distinct target-not-found, input-unavailable, cancelled, timeout, rejected, and unknown-state outcomes. It never retries. Every captured Bitmap is recycled after matching. This primitive is not yet wired into the GenericModePort; action templates and postcondition catalogues are still required.


CI verification for the visual action executor:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51804779750

Unit tests and debug APK assembly passed. The executor's live OpenCV match → Android gesture → postcondition sequence still needs device testing with actual templates.


## User-supplied template catalogue

`vision/TemplateAssetStore.kt` adds an app-private store for independently supplied PNG template crops:
- validates template IDs and confidence thresholds;
- stores images and a versioned JSON catalogue under app-private files;
- optionally stores a bounded search region;
- reports missing/corrupt entries rather than silently inventing defaults;
- exposes a closeable loaded catalogue that recycles its Bitmaps.

No legacy assets are copied or shipped. A UI/import flow for cropping screenshots and saving templates is still not implemented; the store currently provides the storage contract for that future workflow.


CI verification for the user-supplied template store:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51805147417

The store compiles and packages successfully. Its file I/O, Bitmap lifecycle, and catalog recovery behavior have not yet been exercised on device.


## User image import

`vision/TemplateImportRepository.kt` accepts a user-selected image URI, checks image dimensions/pixel count before decoding, and imports it into the app-private store as a PNG. The input Bitmap is recycled after the store writes it.

The repository does not itself launch a picker or crop an image. A future UI must let the user select a screenshot crop, assign a template ID, and review the confidence/search region before saving.


CI verification for the bounded URI image importer:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51805781544

The importer compiles and packages. ContentResolver access, decode limits, and app-private persistence still need on-device validation.


## Dashboard import flow

The dashboard now exposes Import/Replace actions for the three Generic entry templates. It uses Android's document picker, imports the selected image through `TemplateImportRepository`, updates the app-private catalog, and displays imported/missing status. The UI instructs the user to crop each control before import; no automatic crop editor exists yet.

Build verification: https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51806326470

The picker/import flow has not yet been exercised on a physical device.


## Preview lifecycle integration

The capture service now owns the `VisionPipeline` coroutine after explicit user opt-in from the dashboard. It loads the app-private template catalog off the main thread, uses the service's conflated frame channel as the only consumer, publishes Generic recognition/OCR status broadcasts, and closes the catalog on stop. The UI can start/stop preview independently of capture.

The preview does not use the verified visual action executor and cannot issue taps. A future action coordinator must preserve single-consumer frame ownership rather than start a second reader against the same capture channel.

CI build: https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51806952647
