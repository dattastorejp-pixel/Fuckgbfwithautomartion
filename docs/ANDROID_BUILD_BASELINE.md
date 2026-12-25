# Native Android Build Baseline

## Initial toolchain selection

The first native application scaffold uses a deliberately pinned, stable toolchain baseline:

| Component | Version / setting |
|---|---|
| Android Gradle Plugin | 9.4.1 |
| Kotlin | 2.5.0 |
| Gradle distribution target | 9.8.1 |
| JDK | 17 |
| Compile SDK | 37 |
| Target SDK | 36 |
| Minimum SDK | 24 |
| Compose BOM | 2026.09.00 |
| Activity Compose | 1.13.0 |

Compatibility basis:
- Kotlin 2.5.0 documentation lists full Gradle compatibility through 9.8.1 and AGP compatibility through 9.4.1.
- Android's AGP API reference identifies 9.4.1 as the current stable release.
- Android's Compose BOM guide demonstrates BOM 2026.09.00.
- Android Activity release notes list Activity Compose 1.13.0 as stable.

References:
- https://kotlinlang.org/docs/gradle-configure-project.html
- https://developer.android.com/reference/tools/gradle-api
- https://developer.android.com/develop/ui/compose/bom
- https://developer.android.com/jetpack/androidx/releases/activity

## Scaffold decisions

- Single `:app` Gradle module initially. Keep logical packages separated; only split into Gradle modules when dependency boundaries or build performance justify it.
- Kotlin DSL and Gradle version catalog.
- Native Compose UI with no React Native dependencies.
- No legacy automation library dependency is added.
- No AccessibilityService, MediaProjection, overlay, or storage permission is declared yet. Add each only with its implementation and user-facing rationale.
- No image assets or upstream source code have been copied.
- Unit-testable automation state reducer added independently of Android framework classes.

## SDK adjustment from first CI attempt

The first CI build reached Android resource/AAR metadata validation and reported that the stable Compose BOM resolved AndroidX Compose artifacts requiring compileSdk 37. The app's compile SDK and CI SDK installation were raised from 36 to 37. Android 17 (API 37) is published by SDK Manager as package `platforms;android-37.0`; CI installs that exact package and adds the `android-37` directory alias expected by AGP's compileSdk lookup. Target SDK remains 36 deliberately; compile SDK and target SDK are independent settings, so this does not opt the app into API 37 runtime behavior changes.

## Verification status

CI has executed Gradle builds:
- First attempt reached AAR metadata validation and correctly identified the Compose artifacts' compileSdk 37 requirement; the project and SDK install were updated.
- The next attempt passed AAR metadata validation and compiled the main app Kotlin sources, then exposed stale test references to the previous lifecycle-model property name. Those test assertions have been corrected.
- A subsequent CI run is pending/in progress for the corrected source.

No successful unit-test run or APK artifact has yet been confirmed. The Gradle wrapper scripts/JAR have not yet been generated. Treat the scaffold as source committed, not build-verified.

Next build tasks:
1. Confirm `testDebugUnitTest` succeeds.
2. Confirm `assembleDebug` succeeds and retrieve the CI artifact.
3. Generate and commit the official Gradle wrapper using Gradle 9.8.1.
4. Install and launch the app on a device/emulator before claiming runtime verification.


## First successful CI build — 2026-12-25

GitHub Actions run:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51797252778

Source commit: `2a09c6667944aa7ea69496683ae5aa2808ef1126`

Verified CI results:
- `testDebugUnitTest`: passed.
- `assembleDebug`: passed.
- Debug APK artifact uploaded successfully.
- Test report artifact uploaded successfully.

Artifact details:
- GitHub artifact: `granblue-automation-debug`
- Artifact ID: `17852827321`
- ZIP size: 11,224,926 bytes.
- Extracted APK size: 11,695,315 bytes.
- APK SHA-256: `3b00dbbe46e056fd8a50f1ca06e9ef3d395b72f47b24386964e467d6a9935230`

The APK was downloaded from the GitHub Actions artifact and identified by the host file utility as an Android package. This verifies compilation and packaging only. It has not been installed or exercised on a physical device/emulator, and it contains no game-control functionality yet.

The CI workflow is now being updated to generate the official Gradle wrapper and use `./gradlew` for subsequent builds.


## Gradle wrapper committed and verified — 2026-12-25

The official Gradle wrapper was generated with Gradle 9.8.1, used for the unit-test and APK tasks, and committed to `main`.

Wrapper commit: `5402337ef2d23c24957b252a0e32c613a5bcf26c`

Committed wrapper files:
- `gradlew`
- `gradlew.bat`
- `gradle/wrapper/gradle-wrapper.jar`
- `gradle/wrapper/gradle-wrapper.properties`

The wrapper-based CI run passed:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51797878142

- `./gradlew testDebugUnitTest`: passed.
- `./gradlew assembleDebug`: passed.
- APK artifact: `granblue-automation-debug`, artifact ID `17853332145`.
- Extracted APK size: 11,695,315 bytes.
- Latest APK SHA-256: `e4c883e19f6dd85f8489dbc7855361190d80900fe277d1f981f1496329a4a5da`.

This is still build/packaging verification only. Device installation and runtime behavior have not yet been verified.


## MediaProjection implementation build — 2026-12-25

CI run:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51798650976

Source commit: `5c07917d3253ec0585fc1f908db28b1b75226b9c`

- `./gradlew testDebugUnitTest`: passed.
- `./gradlew assembleDebug`: passed.
- Debug APK artifact ID: `17854345259`.
- Extracted APK size: 11,711,927 bytes.
- APK SHA-256: `37021605d189dda666f4a7326e4bda2c89c517519dddd44fb1e98fda1c97605f`.

This build includes the MediaProjection foreground service and dashboard consent controls. It is not yet installed or runtime-tested on a physical Android device.


## Capture lifecycle synchronization build — 2026-12-25

After serializing frame delivery, resize, and cleanup and moving projection-stop handling onto the main thread, wrapper-based CI passed again:

https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51799049380

Source commit: `22a5ff05e79fe561f189a4d8e9438f2a4b498d1a`

- `./gradlew testDebugUnitTest`: passed.
- `./gradlew assembleDebug`: passed.
- Debug APK artifact ID: `17853557593`.
- Extracted APK size: 11,711,927 bytes.
- APK SHA-256: `6f9ab24a7a01996aabe41cf3add83a41d34c57c1e26aabf0074abf3e4cb94245`.

The service remains unverified on physical hardware.


## Accessibility gesture foundation build — 2026-12-25

CI run:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51799709132

Source commit: `b3c86d461638bb1b37dbc4dbf299dc7a4c128a15`

- `./gradlew testDebugUnitTest`: passed (14 unit tests).
- `./gradlew assembleDebug`: passed.
- Debug APK artifact ID: `17853932306`.
- Extracted APK size: 11,729,828 bytes.
- APK SHA-256: `cd02b848254645d1d21d72d13b2d8125b6dbffcd4b10c98cb0c244b52cc3adc2`.

This build includes the gesture-only AccessibilityService and its settings shortcut. Neither capture nor gesture behavior has yet been validated on a physical Android device.


## OpenCV vision foundation build — 2026-12-25

CI run:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51801494665

Source commit: `cd67d75e022f76589758e622f59213f8217ce113`

- `./gradlew testDebugUnitTest`: passed.
- `./gradlew assembleDebug`: passed with `org.opencv:opencv:5.1.0`.
- APK alignment verification: passed using `zipalign -c -P 16`.
- 16 KB ELF LOAD alignment verification: passed for arm64-v8a and x86_64.
- Debug APK artifact ID: `17853844839`.

This verifies compile, package, and static alignment only. Native OpenCV startup, bitmap conversion, and template matching still require runtime verification on an Android device/emulator.


## ML Kit OCR foundation build — 2026-12-25

CI run:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51802078008

Source commit: `2b37f4b3aaa57b0aef1e68653337cd94c0387800`

- `./gradlew testDebugUnitTest`: passed.
- `./gradlew assembleDebug`: passed with Google Play services ML Kit Latin 19.0.2 and Japanese 16.0.2 clients.
- APK alignment verification: passed using `zipalign -c -P 16`.
- 16 KB ELF LOAD alignment verification: passed for arm64-v8a and x86_64.
- Debug APK artifact ID: `17855610706`.

This verifies compile and packaging only. OCR model availability, download behavior, and recognition quality remain device-test items.


## Vision pipeline and combat parser/validator build — 2026-12-25

CI run:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51803629257

Source commit: `b6b5fbb6f4fa106641420d07127a8c55eba9c469`

- `./gradlew testDebugUnitTest`: passed.
- `./gradlew assembleDebug`: passed.
- APK zip alignment verification: passed for all generated ABI-split APKs.
- 16 KB ELF LOAD alignment verification: passed for arm64-v8a and x86_64.
- Debug APK artifact ID: `17855289886`.

This build includes the bounded recognition pipeline, Generic OpenCV detector, strict typed combat parser, and static combat policy validator. It remains CI-only verification; no physical-device installation or game interaction has been tested.


## Gated combat interpreter build — 2026-12-25

CI run:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51804052488

Source commit: `ab57dfef865cd16d19de2a887250f05a9eae6a57`

- `./gradlew testDebugUnitTest`: passed.
- `./gradlew assembleDebug`: passed.
- APK zip alignment verification: passed for all generated ABI-split APKs.
- 16 KB ELF LOAD alignment verification: passed for arm64-v8a and x86_64.
- Debug APK artifact ID: `17855856593`.

This build includes the typed combat interpreter contract and fake-port tests. No concrete combat-control port or live game execution is present.


## Generic one-cycle mode foundation build — 2026-12-25

CI run:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51804451760

Source commit: `361db5631b085da82184929bb6d20bf5680405cf`

- `./gradlew testDebugUnitTest`: passed, including Generic fake-port state-machine tests.
- `./gradlew assembleDebug`: passed.
- APK zip alignment verification: passed for all generated ABI-split APKs.
- 16 KB ELF LOAD alignment verification: passed for arm64-v8a and x86_64.
- Debug APK artifact ID: `17856480544`.

This is still a port-driven state machine. It does not perform real game input; physical-device tests and a concrete vision-backed GenericModePort remain open.


## Verified visual action executor build — 2026-12-25

CI run:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51804779750

Source commit: `b1b2b0776dfb6efaa1b619d59381c26d8fcc6bf5`

- `./gradlew testDebugUnitTest`: passed.
- `./gradlew assembleDebug`: passed.
- APK zip alignment verification: passed for all generated ABI-split APKs.
- 16 KB ELF LOAD alignment verification: passed for arm64-v8a and x86_64.
- Debug APK artifact ID: `17856315983`.

The visual action executor compiles and packages. Its target matching, AccessibilityService tap, and postcondition loop have not been exercised on a physical device.


## User-supplied template asset store build — 2026-12-25

CI run:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51805147417

Source commit: `bc453f92686ff3b2371d2dc5193118580c0e6fd5`

- `./gradlew testDebugUnitTest`: passed.
- `./gradlew assembleDebug`: passed.
- APK zip alignment verification: passed for all generated ABI-split APKs.
- 16 KB ELF LOAD alignment verification: passed for arm64-v8a and x86_64.
- Debug APK artifact ID: `17856347462`.

This confirms the template-store implementation compiles and packages. No screenshot crop/import UI or device-side template calibration exists yet.


## Generic template catalog adapter build — 2026-12-25

CI run:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51805442920

Source commit: `1eb82d47faa7d30a461f0c7bd779fea78ab21d7e`

- `./gradlew testDebugUnitTest`: passed.
- `./gradlew assembleDebug`: passed.
- APK zip alignment verification: passed for all generated ABI-split APKs.
- 16 KB ELF LOAD alignment verification: passed for arm64-v8a and x86_64.
- Debug APK artifact ID: `17855987855`.

The Generic catalog adapter compiles and packages. The catalog has no game templates until user-provided crops are imported.


## User image import repository build — 2026-12-25

CI run:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51805781544

Source commit: `d7b113ea2c7012799a75ebef5435c4ac7b42e35d`

- `./gradlew testDebugUnitTest`: passed.
- `./gradlew assembleDebug`: passed.
- APK zip alignment verification: passed for all generated ABI-split APKs.
- 16 KB ELF LOAD alignment verification: passed for arm64-v8a and x86_64.
- Debug APK artifact ID: `17856452896`.

The URI image-import repository compiles and packages. No picker/crop UI or on-device import exercise has been completed.


## Template import dashboard build — 2026-12-25

CI run:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51806326470

Source commit: `658e4c9eb15da76948dba1082d39c9d732dc55f4`

- `./gradlew testDebugUnitTest`: passed.
- `./gradlew assembleDebug`: passed.
- APK zip alignment verification: passed for all generated ABI-split APKs.
- 16 KB ELF LOAD alignment verification: passed for arm64-v8a and x86_64.
- Debug APK artifact ID: `17856212432`.

The dashboard now offers a document picker for the three Generic entry-control templates. The UI/import code compiles; actual file selection, import, and calibrated recognition have not been tested on device.


## Service-owned recognition preview build — 2026-12-25

CI run:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51806952647

Source commit: `9dbed043b2f5cf94098be985e3bf93015a939b35`

- `./gradlew testDebugUnitTest`: passed.
- `./gradlew assembleDebug`: passed.
- APK zip alignment verification: passed for all generated ABI-split APKs.
- 16 KB ELF LOAD alignment verification: passed for arm64-v8a and x86_64.
- Debug APK artifact ID: `17856372856`.

The capture foreground service now owns an opt-in recognition preview job. The dashboard can start/stop it and display Generic detector status plus OCR text. This build does not establish that MediaProjection, model downloads, or OCR work correctly on a physical device.
