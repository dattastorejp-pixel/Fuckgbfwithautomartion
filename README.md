# Granblue Automation Android

A modern native Android automation application for Granblue Fantasy.

## Confirmed direction

- **Platform:** Android
- **Language:** Kotlin
- **UI:** Jetpack Compose
- **Architecture:** Native Android; no React Native layer
- **First release:** Modernize the original Granblue Automation Android feature set

The project will preserve useful existing behavior while replacing fragile infrastructure with modular, testable components.

## Core systems planned

- MediaProjection-based screen capture
- AccessibilityService-based input
- OpenCV-based visual recognition with a replaceable OCR interface
- Central automation state machine and bounded recovery
- Rebuilt combat-script parser, validator, and interpreter
- Modular farming modes sharing common automation services
- Typed settings, structured logs, run history, and diagnostics

## Current development status

**Stage 0 — Source audit: active. Stage 1 — Native foundation: started.**

The repository now contains:
- Native Kotlin/Compose Android application scaffold and initial dashboard.
- Explicit automation lifecycle reducer with pause, resume, recovery, stop, and failure transitions.
- Unit tests for lifecycle transitions.
- Farming-mode identifiers and a Generic start-state resolver with tests.
- Android CI workflow for unit tests and debug APK assembly.
- Source audits covering the original app, 13 farming modes, combat command baseline, exact legacy CV library services, Android lifecycle integration, and image asset inventory.

The native project has a committed Gradle 9.8.1 wrapper. Wrapper-based CI has passed all 10 unit tests and assembled/uploaded a debug APK. A user-consented MediaProjection foreground service and dashboard controls are implemented and pass wrapper-based CI unit tests and debug APK assembly. The capture flow has not been tested on a physical device. Accessibility input, vision matching, combat execution, and farming automation are not implemented yet.

## Project documentation

- [Development plan](docs/DEVELOPMENT_PLAN.md)
- [Legacy source audit](docs/LEGACY_SOURCE_AUDIT.md)
- [Farming mode migration matrix](docs/FARMING_MODE_MIGRATION_MATRIX.md)
- [Combat script compatibility](docs/COMBAT_SCRIPT_COMPATIBILITY.md)
- [Android service lifecycle audit](docs/ANDROID_SERVICE_LIFECYCLE_AUDIT.md)
- [MediaProjection capture design](docs/MEDIA_PROJECTION_DESIGN.md)
- [Accessibility input design](docs/ACCESSIBILITY_INPUT_DESIGN.md)
- [Legacy image asset inventory](docs/LEGACY_IMAGE_ASSET_INVENTORY.md)
- [Android build baseline](docs/ANDROID_BUILD_BASELINE.md)
- [Generic farming vertical slice](docs/GENERIC_VERTICAL_SLICE.md)

## Engineering principles

1. Audit before porting; preserve observed behavior, not assumptions.
2. Keep UI, automation orchestration, vision, input, combat, and farming responsibilities separate.
3. Prefer screen-state recognition over blind coordinates and fixed delays.
4. Use bounded recovery and stop safely when the current state is unknown.
5. Do not claim a feature is working until it has been built and tested.
6. Keep diagnostics sufficient to explain failed automation runs.
7. Do not copy upstream source or image assets until reuse rights are clear.

## Project status boundaries

The dashboard is intentionally non-operational until the capture, vision, input, and automation services are implemented. No APK or live farming capability is being presented as ready.
