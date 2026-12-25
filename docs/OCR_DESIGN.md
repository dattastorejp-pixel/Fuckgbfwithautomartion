# OCR Design

## Engine choice

Use Google ML Kit Text Recognition v2 through Google Play services:
- Latin: `com.google.android.gms:play-services-mlkit-text-recognition:19.0.2`
- Japanese: `com.google.android.gms:play-services-mlkit-text-recognition-japanese:16.0.2`

These are the current versions listed in Google's 2026-10-26 ML Kit release notes. The Play services delivery option keeps the app download smaller than bundling each script model, but the models may need to download before first recognition.

Official references:
- https://developers.google.com/ml-kit/release-notes
- https://developers.google.com/ml-kit/vision/text-recognition/v2/android

The manifest requests automatic model download for `ocr` and `ocr_japanese`. Runtime still needs to handle model-not-ready or offline conditions without blocking the automation lifecycle.

## Current implementation

Files:
- `vision/OcrModels.kt`
- `vision/MlKitOcrEngine.kt`

The implementation:
- Uses the existing MediaProjection Bitmap frame as the OCR input.
- Runs Latin and Japanese recognition sequentially to avoid competing OCR jobs.
- Returns line text, optional pixel bounds, script identifier, and source frame timestamp/dimensions/rotation.
- Serializes recognition calls through a mutex.
- Returns typed failures for closed engines, recycled Bitmaps, and recognizer/runtime errors.
- Closes both recognizers through `OcrEngine.close()`.

The engine is not yet connected to a frame-processing pipeline or screen-state classifier. It does not trigger gestures.

## Runtime and correctness requirements

- OCR results are observations, not proof of a screen state.
- Preserve the frame metadata with every result; reject OCR-derived targets if their source frame is stale or geometry no longer matches.
- Model download may be unavailable or incomplete. Treat this as a recoverable capability-unavailable state, not as empty text.
- Avoid processing every captured frame; use bounded sampling/backpressure in the future pipeline.
- Validate Japanese, Latin, numerals, and mixed-language text against representative, user-authorized game screenshots.
- Keep OCR and template matching independent so a failure in one does not silently masquerade as a negative result from the other.

## CI verification — 2026-12-25

Run: https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51802078008

Source commit: `2b37f4b3aaa57b0aef1e68653337cd94c0387800`

- `./gradlew testDebugUnitTest`: passed.
- `./gradlew assembleDebug`: passed with both ML Kit clients.
- APK zip alignment check: passed.
- 16 KB ELF alignment checks: passed for arm64-v8a and x86_64.
- Debug APK artifact ID: `17855610706`.

This verifies dependency resolution and APK packaging. It does not prove that Google Play services has downloaded the OCR models or that recognition quality is sufficient on a device.


## Pipeline integration

The OCR engine is now invoked by `VisionPipeline` after the Generic template scan. OCR and template matching share the same captured frame and timestamp. The pipeline owns and recycles the screenshot Bitmap only after both engines finish. OCR remains observational and does not independently authorize any game input.


## Service preview integration

The capture foreground service can now start an opt-in recognition preview job. It is the sole consumer of the conflated capture frame channel while preview runs, and it owns the loaded template catalog until the pipeline stops. The dashboard displays OCR text and the Generic detector's incomplete/unknown/recognized status.

The preview is observational only. It has no AccessibilityService dependency and does not issue game input. Stop capture also stops preview and releases the catalog/recognizers.

CI build: https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51806952647

Physical-device capture, model availability, and recognition quality remain unverified.
