# Granblue Automation Android

A modern native Android automation application for Granblue Fantasy.

## Direction

- **Platform:** Android
- **Language:** Kotlin
- **UI:** Jetpack Compose
- **Architecture:** Native Android; no React Native layer
- **First release:** Modernize the original Granblue Automation Android feature set

The project will preserve useful existing automation behavior while replacing fragile infrastructure with modular, testable components.

## Core systems

- MediaProjection-based screen capture
- AccessibilityService-based input
- OpenCV-based visual recognition with an OCR abstraction
- Central automation state machine and recovery handling
- Rebuilt combat-script interpreter and validator
- Modular farming modes sharing common automation services
- Typed settings, structured logs, run history, and diagnostics

## Development status

**Stage 0 — Repository bootstrap and migration audit (active)**

The repository is being established as the native successor project. The original application and its shared CV library must be audited before feature migration begins.

See [docs/DEVELOPMENT_PLAN.md](docs/DEVELOPMENT_PLAN.md) for the staged roadmap, architecture decisions, and acceptance criteria. The initial findings from the upstream source review are recorded in [docs/LEGACY_SOURCE_AUDIT.md](docs/LEGACY_SOURCE_AUDIT.md), with the mode-by-mode first-pass inventory in [docs/FARMING_MODE_MIGRATION_MATRIX.md](docs/FARMING_MODE_MIGRATION_MATRIX.md) the legacy command baseline in [docs/COMBAT_SCRIPT_COMPATIBILITY.md](docs/COMBAT_SCRIPT_COMPATIBILITY.md), and the Android permission/service review in [docs/ANDROID_SERVICE_LIFECYCLE_AUDIT.md](docs/ANDROID_SERVICE_LIFECYCLE_AUDIT.md).

## Engineering principles

1. Audit before porting; preserve observed behavior, not assumptions.
2. Keep UI, automation orchestration, vision, input, combat, and farming responsibilities separate.
3. Prefer screen-state recognition over blind coordinates and fixed delays.
4. Use bounded recovery and stop safely when the current state is unknown.
5. Do not claim a feature is working until it has been built and tested.
6. Keep diagnostics sufficient to explain failed automation runs.

## Project status

This repository currently contains the initial project documentation. Application code, builds, and runtime behavior have not yet been implemented or verified.
