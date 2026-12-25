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
- Gesture-only AccessibilityService input
- OpenCV-based visual recognition with a replaceable OCR interface
- Central automation state machine and bounded recovery
- Rebuilt combat-script parser, validator, and interpreter
- Modular farming modes sharing common automation services
- Typed settings, structured logs, run history, and diagnostics

## Current development status

**Stage 0 — Source audit: active. Stage 1 — Native foundation: build-verified. Stage 2 — Capture/input, OpenCV matcher, and Latin/Japanese OCR foundations: build-verified, device verification pending.**

The repository contains:
- Native Kotlin/Compose application scaffold and dashboard.
- Explicit automation lifecycle reducer with pause, resume, recovery, stop, and failure transitions.
- Farming-mode identifiers, Generic start-state resolver, and one-cycle Generic mode state machine behind a verified-action port.
- MediaProjection foreground service with user consent, frame queue, resize handling, and bounded frame retrieval.
- Gesture-only AccessibilityService with manual settings enablement, fresh-frame coordinate validation, serialized tap/swipe dispatch, and typed results.
- Initial OpenCV multi-scale template matcher, verified visual action primitive requiring a fresh-frame postcondition, and app-private store/import repository for user-supplied template images.
- ML Kit OCR foundation for Latin and Japanese text, returning line boxes and source-frame metadata.
- Initial strict typed combat-script parser, static policy validator, and gated interpreter contract (no concrete game-control port yet).
- Unit tests for lifecycle, Generic entry-state resolution, input-target validation, vision geometry, and combat parsing.

**Latest CI:** unit tests, debug APK assembly, APK zip alignment, and 16 KB ELF alignment checks pass with the opt-in service-owned recognition preview, template import dashboard, vision pipeline, verified visual action executor, template store/import repository, Generic template adapter, gated combat interpreter, and Generic one-cycle state machine included:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51806952647

The APK has not been installed or tested on a physical device. An opt-in recognition preview now runs inside the capture service and reports OCR/Generic detector status, but it does not issue game input. Calibrated screen-state recognition, a concrete game-control port, and live farming are not implemented.

## Project documentation

- [Development plan](docs/DEVELOPMENT_PLAN.md)
- [Legacy source audit](docs/LEGACY_SOURCE_AUDIT.md)
- [Farming mode migration matrix](docs/FARMING_MODE_MIGRATION_MATRIX.md)
- [Combat script compatibility](docs/COMBAT_SCRIPT_COMPATIBILITY.md)
- [Android service lifecycle audit](docs/ANDROID_SERVICE_LIFECYCLE_AUDIT.md)
- [MediaProjection capture design](docs/MEDIA_PROJECTION_DESIGN.md)
- [Accessibility input design](docs/ACCESSIBILITY_INPUT_DESIGN.md)
- [OpenCV vision design](docs/OPENCV_VISION_DESIGN.md)
- [OCR design](docs/OCR_DESIGN.md)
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

The dashboard does not start farming. Gesture primitives are not wired to game automation; every future action must originate from a fresh recognized screen target and be verified by a post-action screen state. No live farming capability is being presented as ready.
