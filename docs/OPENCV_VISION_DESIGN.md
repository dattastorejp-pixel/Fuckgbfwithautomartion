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

OpenCV's official Android AAR is large and bundles native libraries. Before a release:
- Inspect the packaged ABIs and resulting APK size.
- Verify ELF load-segment alignment for 16 KB page-size devices.
- Run Android's `zipalign -c -P 16` check on APKs.
- Test native initialization and Mat operations on a physical device and a 16 KB page-size emulator/device.

## Current status

The dependency, runtime initialization, matcher, and pure geometry/result models are in source. CI build/test verification is pending. OpenCV native initialization and template matching have not yet been exercised on a device or emulator.
