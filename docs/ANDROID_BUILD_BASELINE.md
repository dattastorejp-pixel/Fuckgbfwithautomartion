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

The project files have been committed to GitHub, but no Gradle build has yet been run in a local or CI environment. The Gradle wrapper scripts/JAR have not yet been generated. Treat the scaffold as source committed, not build-verified.

Next build task:
1. Generate the official Gradle wrapper using Gradle 9.8.1.
2. Run `testDebugUnitTest` and `assembleDebug`.
3. Fix all compile/test failures before adding platform services.
