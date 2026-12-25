# Development Plan

## 1. Product objective

Build a modern native Android successor to the original Granblue Automation Android application. The first release focuses on modernizing existing user-facing automation capabilities, not adding speculative features.

## 2. Confirmed architecture

| Area | Decision |
|---|---|
| Android implementation | Native Kotlin |
| UI | Jetpack Compose |
| Screen capture | Android MediaProjection |
| Input | AccessibilityService |
| Visual recognition | OpenCV |
| OCR | Behind a replaceable interface; choose implementation after evaluation |
| Automation | Central Kotlin orchestration and explicit state machine |
| Combat | Separate parser, validator, interpreter, and command model |
| Farming | Independent mode modules over shared core services |
| Persistence | Typed settings and versioned local data |
| Diagnostics | Structured logs, screenshots, run history, failure reports |

React Native is not part of the target architecture. Social integrations are excluded from the core first-release scope.

## 3. Target module boundaries

Initial logical boundaries (the exact Gradle module split will be chosen after the source audit):

- `app`: Compose screens, navigation, application entry point
- `core-automation`: job lifecycle, orchestration, state machine
- `core-capture`: MediaProjection lifecycle and screenshot frames
- `core-input`: validated AccessibilityService actions
- `core-vision`: OpenCV matching, OCR interface, screen classification
- `core-recovery`: bounded recovery policies and failure classification
- `combat`: script model, parser, validator, interpreter, commands
- `farming`: shared farming contracts and individual mode implementations
- `data`: settings, profiles, templates, scripts, run history
- `diagnostics`: logging, screenshot evidence, reports

Avoid creating a separate Gradle module for every small package until there is a demonstrated build or ownership benefit.

## 4. Core execution model

The automation manager owns each run. The UI sends explicit commands and observes state; it does not directly perform game actions.

Expected lifecycle:

`IDLE -> INITIALIZING -> NAVIGATING -> PREPARING -> COMBAT -> RESULTS`

Any unexpected or untrusted screen state transitions to `RECOVERING`. Recovery is bounded. If the state cannot be identified or safely restored, the run stops with a diagnostic reason.

Pause, resume, and stop must be explicit operations. Stop must prevent new actions and leave the application in a known safe state where possible.

## 5. First-release feature scope

Modernize the original feature set, subject to source audit and feasibility validation:

- Quest
- Raid
- Coop
- Event
- Arcarum and Arcarum Sandbox
- Guild Wars
- Dread Barrage
- Proving Grounds
- ROTB
- Special
- Xeno Clash
- Generic farming

Shared first-release capabilities:

- Combat scripts and script validation
- Party and summon configuration where supported by the original workflows
- Screenshot capture and visual diagnostics
- Calibration and reusable screen profiles
- Run progress, history, and structured logs
- Safe pause, resume, stop, and bounded recovery

Each mode must have an explicit compatibility record. Do not mark a mode complete merely because its menu or configuration screen exists.

## 6. Migration rules

1. Inspect the original source and shared CV library before porting behavior.
2. Record each mode's navigation flow, prerequisites, screen transitions, actions, and completion criteria.
3. Separate reusable algorithms from UI-specific and device-specific code.
4. Preserve existing combat-script behavior where it is understood and safe; document intentional incompatibilities.
5. Do not invent endpoints, coordinates, templates, OCR strings, or game-state assumptions.
6. Prefer confidence-scored recognition and normalized screen regions to device-specific absolute coordinates.
7. Validate all automation actions against the latest recognized state.
8. Keep recovery retries bounded and observable.
9. Keep secrets, account credentials, and personal data out of source control and diagnostic logs.

## 7. Delivery stages

### Stage 0 — Repository bootstrap and source audit

- Establish project documentation and decision records.
- Inspect the original Android repository and its shared CV dependency.
- Inventory farming modes, combat commands, settings, permissions, and dependencies.
- Record reuse/adapt/rebuild decisions and unresolved compatibility questions.
- Produce a migration matrix with evidence and confidence.

**Exit criteria:** The migration specification is sufficiently complete to make implementation choices without guessing.

### Stage 1 — Native Android foundation

- Create the Kotlin/Compose Android project.
- Establish build configuration, app identity, navigation, and theme.
- Implement permission and service lifecycle handling.
- Add typed configuration and persistent storage.
- Add structured logging and a minimal diagnostics surface.

**Exit criteria:** Debug app builds and launches; settings persist; permission states are visible and handled.

### Stage 2 — Capture and input foundation

- Implement MediaProjection capture lifecycle.
- Implement AccessibilityService connection and validated input primitives.
- Handle rotation, resolution changes, service interruption, and permission revocation.
- Add capture/input diagnostics.

**Exit criteria:** Screenshots and controlled input actions are reproducible on a supported test device.

### Stage 3 — Vision and calibration

- Integrate OpenCV.
- Implement template matching, scale handling, normalized regions, and confidence thresholds.
- Evaluate OCR options using representative screenshots.
- Implement screen-state classification and visual debugging.

**Exit criteria:** Detection tests cover representative screens and report confidence and failure reasons.

### Stage 4 — Combat engine

- Define a typed command model.
- Implement parser, validator, interpreter, and command execution contracts.
- Add compatibility tests for known legacy scripts.
- Add safe handling for missing characters, unavailable skills, invalid targets, and unexpected battle states.

**Exit criteria:** Supported scripts parse, validate, and execute deterministically in controlled tests.

### Stage 5 — Farming migration

- Implement a shared farming-mode contract.
- Migrate modes incrementally, beginning with the simplest well-understood flow.
- Reuse shared navigation, vision, input, combat, and result handling.
- Track each mode against its compatibility checklist.

**Exit criteria:** Each claimed mode has an end-to-end test record for its supported path.

### Stage 6 — Recovery and reliability

- Classify common failures.
- Implement bounded retry and recovery policies.
- Add pause/resume/stop safety tests.
- Validate disconnect, popup, timeout, unknown-screen, and service-loss behavior.

**Exit criteria:** Known failure scenarios either recover safely or stop with useful diagnostics.

### Stage 7 — First release

- Complete supported-mode regression testing.
- Validate settings migration and script compatibility.
- Verify permissions and service recovery.
- Build debug and release APKs.
- Record exact build results and test evidence.
- Publish installation instructions and release notes.

**Exit criteria:** Release APK is built and installation/runtime checks are documented. Never describe an untested path as verified.

## 8. Explicitly deferred

Unless the first-release audit shows a hard dependency, defer:

- Automatic party optimization
- AI-generated combat strategies
- Cloud synchronization
- Script marketplace
- Multi-account management
- Advanced analytics
- Automatic template learning
- Twitter/Discord integrations

## 9. First-release acceptance checklist

- [ ] Native Kotlin/Compose application builds and launches.
- [ ] MediaProjection lifecycle is handled safely.
- [ ] AccessibilityService actions are validated and observable.
- [ ] Vision detections expose confidence and diagnostics.
- [ ] Combat scripts are parsed and validated before execution.
- [ ] Each included farming mode has an end-to-end verification record.
- [ ] Unknown states do not trigger blind action loops.
- [ ] Pause, resume, and stop behavior is tested.
- [ ] Settings and run history persist correctly.
- [ ] Debug and release APKs are built and verified separately.

## 10. Current status

At the time this plan was added, the repository contained only its initial README. No Android application source, Gradle build, APK, or runtime test result had been verified. Stage 0 is active; implementation has not yet started.


## 11. Live progress snapshot — 2026-12-25

### Stage 0 — Audit

Completed in the first pass:
- [x] Original application architecture, Gradle configuration, settings surface, and central Game coordinator inspected.
- [x] All 13 farming-mode source files structurally scanned.
- [x] Initial mode-by-mode migration matrix written.
- [x] Combat interpreter entry loop and partial command grammar extracted.
- [x] Exact shared library tag 1.1.15 identified and key service/CV source files inspected.
- [x] Android host manifest, MainActivity, and React Native StartModule integration inspected.
- [x] Initial license/reuse gate documented.

Still open:
- [ ] Complete every farming mode's full branch/error-path audit.
- [ ] Finish complete combat grammar and legacy script test corpus.
- [ ] Inspect all template assets and their reuse rights.
- [ ] Confirm original app license/permission status.
- [ ] Finish current Android API and MediaProjection/Accessibility design review.

### Stage 1 — Native foundation

Committed:
- [x] Kotlin DSL Gradle project and version catalog.
- [x] Single `:app` module with native Kotlin and Compose plugins.
- [x] Native Compose launcher and initial dashboard.
- [x] Pure automation lifecycle reducer with recovery, pause, resume, stop, and failure transitions.
- [x] Unit tests for lifecycle transitions.
- [x] First-release farming mode identifiers.
- [x] Generic start-state resolver and tests for active combat, Coop room, results, unknown, and ambiguous detections.
- [x] GitHub Actions workflow for unit tests and debug APK assembly.

Verified:
- [x] CI completes all 10 unit tests successfully.
- [x] CI assembles and uploads the debug APK.
- [x] APK artifact downloaded and identified as an Android package.

Also verified:
- [x] Official Gradle wrapper scripts and JAR generated, committed, and used successfully by CI.

Still not verified:
- [ ] App is installed and launched on a device/emulator.

### Current implementation boundary

The dashboard is deliberately honest: Start/Stop controls are disabled until the capture, input, and automation services exist. The state reducer and Generic resolver are pure domain logic only; they do not interact with the game. No game automation action is currently implemented.


### Stage 2 — Capture/input foundation (started)

Committed and build-verified:
- [x] MediaProjection consent flow from the Activity.
- [x] Non-exported MediaProjection foreground service with required manifest permission/type.
- [x] One VirtualDisplay per projection session and callback-driven cleanup.
- [x] ImageReader frame acquisition with bounded latest-frame delivery.
- [x] Capture resize handling and frame Bitmap ownership rules.
- [x] Dashboard capture start/stop controls and service status.
- [x] CI unit tests and debug APK assembly pass with the capture service included.

Still open:
- [ ] Install and test consent, start, stop, and notification behavior on a physical device.
- [ ] Validate captured pixels, color/stride conversion, rotation, and single-app capture resizing.
- [ ] Add the AccessibilityService and validated input primitives.
- [ ] Test repeated capture start/stop, system stop, and process interruption.


Stage 2 additional progress:
- [x] Gesture-only AccessibilityService with `canRetrieveWindowContent=false`.
- [x] Manual settings shortcut and live connection status.
- [x] Timestamped target validation, screen bounds checks, serialized gesture dispatch, bounded timeout, and typed results.
- [x] Four input-target validation tests; all 14 project unit tests pass.
- [x] Debug APK assembled with both capture and input services.

Still open:
- [ ] Physical-device verification of Accessibility Settings enable/disable, tap/swipe completion/cancellation, and screen rotation.
- [ ] Wire vision detections to InputTarget creation.
- [ ] Add expected post-action screen-state verification before any farming action can proceed.


### Stage 2 additional progress — OpenCV matcher

- [x] Pin official OpenCV Android AAR 5.1.0.
- [x] Initialize the bundled OpenCV runtime from the Application lifecycle.
- [x] Implement bounded multi-scale template matching with confidence/scale output.
- [x] Preserve screenshot timestamp, dimensions, and display rotation in each match.
- [x] Add pure tests for search-region clipping and match-to-input-target mapping.
- [x] CI unit tests, debug APK assembly, APK zip alignment, and 16 KB ELF checks pass.

Still open:
- [ ] Exercise OpenCV native initialization and actual Mat matching on Android hardware/emulator.
- [ ] Connect capture frames to a background vision pipeline with bounded processing and frame ownership.
- [ ] Add template catalogue/provenance, OCR interface, and screen-state classifier.
- [ ] Verify post-action state before any gesture is allowed by the coordinator.


### Stage 2 additional progress — OCR foundation

- [x] Pin Google Play services ML Kit Text Recognition v2 for Latin and Japanese.
- [x] Request automatic OCR model downloads through manifest metadata.
- [x] Implement a serialized OCR engine returning line text, pixel bounds, script, and source-frame metadata.
- [x] Keep OCR failures explicit and separate from a valid empty-text result.
- [x] CI unit tests, debug APK assembly, APK zip alignment, and 16 KB ELF checks pass with ML Kit included.

Still open:
- [ ] Verify model availability/download and OCR results on a physical device.
- [ ] Validate recognition quality on permission-cleared Japanese and English game screenshots.
- [ ] Connect capture, template matching, and OCR through a bounded backpressure-aware vision pipeline.
- [ ] Implement screen-state classification and post-action verification.


### Stage 2 additional progress — Generic recognition pipeline

- [x] Add OpenCV-backed detection for the three documented Generic entry controls.
- [x] Distinguish PRESENT, ABSENT, and UNAVAILABLE evidence; incomplete detector coverage cannot authorize a path.
- [x] Add tests for positive matches, missing templates, matcher failures, unknown states, and ambiguous states.
- [x] Add a bounded latest-frame pipeline that runs Generic matching and OCR, preserves frame metadata, and recycles transferred Bitmaps.
- [ ] Bind the pipeline to the MediaProjection service lifecycle and expose explicit start/stop status.
- [ ] Supply permission-cleared and calibrated control templates.
- [ ] Add a screen-state classifier and post-action transition verifier.
- [ ] Build a fake input port and Generic mode state machine before any live input wiring.


### Combat script parser foundation

- [x] Define typed command models and line-numbered parse diagnostics.
- [x] Parse audited command families with exact token matching and strict slot validation.
- [x] Handle comments and dot-chained commands, including decimal wait arguments.
- [x] Reject malformed/unknown commands and out-of-range or excessive waits before any execution.
- [ ] Expand parser compatibility tests against a verified legacy script corpus.
- [ ] Implement semantic validation against current battle/screen evidence.
- [ ] Implement a fake input port and deterministic combat interpreter state machine.


- [x] Add static combat policy checks for consumable authorization and Raid/Twitter backup boundaries.
- [ ] Keep the parser/validator non-executing until the state-aware interpreter and verified action ports exist.


Latest CI verification:
- [x] Vision pipeline, Generic detector, combat parser, and static validator compile.
- [x] Full project unit-test task passes.
- [x] Debug APK assembles and passes APK/16 KB native alignment checks.

CI run: https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51803629257

Still no physical-device test or live game automation.


### Combat interpreter foundation

- [x] Add a typed command execution port with explicit verified/timeout/unknown/failure outcomes.
- [x] Route turn synchronization through a bounded timeout.
- [x] Route waits through a pause/stop-aware gate contract.
- [x] Validate the entire script before the first execution-port call.
- [x] Stop immediately on unknown state or any non-success outcome; no blind retry.
- [ ] Implement a concrete vision-backed combat port only after combat templates and postcondition checks are available.


Combat interpreter CI verification:
- [x] Gated interpreter, static validator, parser, and fake-port tests pass the unit-test task.
- [x] Debug APK assembles with the interpreter foundation.
- [x] APK zip alignment and 16 KB ELF checks pass.

CI run: https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51804052488

Still open: implement the actual vision-backed port and prove every combat action's postcondition on device.


### Generic mode state-machine foundation

- [x] Implement the three documented Generic entry paths behind a typed port.
- [x] Make the mode one-cycle; keep run counts/progress in the outer job controller.
- [x] Stop on AP unknown, failed transitions, and unknown combat outcomes.
- [x] Keep Coop return/cleanup separate and only after verified victory plus loot.
- [x] Add fake-port tests for all three paths and important stop conditions.
- [ ] Implement a concrete vision-backed port after the required templates and postcondition detectors are available.


Generic mode foundation CI:
- [x] One-cycle Generic state machine and fake-port tests pass.
- [x] Debug APK assembles with the Generic mode foundation.
- [x] APK zip alignment and 16 KB ELF checks pass.

CI run: https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51804451760

Still open: real templates, vision-backed port, verified transitions, and controlled device tests.


### Verified visual action foundation

- [x] Add a generic visual action executor: detect target → dispatch fresh-frame tap → detect expected postcondition.
- [x] Preserve target-frame timestamp/dimensions/rotation through AccessibilityService validation.
- [x] Return typed target/input/timeout/unknown-state outcomes and never retry.
- [ ] Populate action-specific target and postcondition templates.
- [ ] Wire the executor into the Generic mode port.
- [ ] Validate transitions on a physical device before enabling any live farming path.


Visual action executor CI:
- [x] Executor compiles and packages with OpenCV and AccessibilityService.
- [x] Unit-test task passes.
- [x] Debug APK and 16 KB alignment checks pass.

CI run: https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51804779750

Device-level matching, gesture dispatch, and postcondition verification remain open.


### Template asset storage

- [x] Add versioned app-private storage for user-supplied PNG template crops.
- [x] Validate IDs, confidence thresholds, and search-region dimensions.
- [x] Load catalog entries with explicit diagnostics and deterministic Bitmap cleanup.
- [ ] Add a user-facing screenshot crop/import/calibration workflow.
- [ ] Populate Generic controls from permission-cleared screenshots and test their confidence thresholds.


Template store CI:
- [x] Versioned app-private template store compiles and packages.
- [x] Unit-test task and debug APK assembly pass.
- [x] APK zip alignment and 16 KB ELF checks pass.

CI run: https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51805147417

Still open: import/crop UI, on-device storage validation, and calibrated template fixtures.


Generic template adapter CI:
- [x] Generic template ID mapping compiles and packages.
- [x] Unit-test task and debug APK assembly pass.
- [x] APK zip alignment and 16 KB ELF checks pass.

CI run: https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51805442920


- [x] Add a bounded URI-based image import repository for user-supplied template images.
- [ ] Add the actual document picker and crop/region editor UI.


User image import repository CI:
- [x] URI-based bounded image importer compiles and packages.
- [x] Unit-test task and debug APK assembly pass.
- [x] APK zip alignment and 16 KB ELF checks pass.

CI run: https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51805781544

Still open: document picker, crop/region editor, and actual template calibration.


### Template import dashboard

- [x] Add document picker actions for Attack, Coop Start, and Play Again template IDs.
- [x] Display imported/missing state and import feedback.
- [x] Build and unit-test task pass with the dashboard integration.
- [ ] Exercise picker, content URI permissions, and persistence on device.
- [ ] Add on-screen crop/region calibration editor.
- [ ] Use imported templates in a live recognition preview.


### Recognition preview service integration

- [x] Add explicit dashboard start/stop controls for recognition preview.
- [x] Run the bounded OpenCV/OCR pipeline in the capture foreground service, not the Activity lifecycle.
- [x] Load user templates off the main thread and keep them alive only for the preview session.
- [x] Broadcast Generic detection status and OCR text to the dashboard.
- [x] Stop the preview and close OCR/template resources when capture ends.
- [ ] Validate MediaProjection frame delivery, OCR model downloads, and text quality on device.
- [ ] Integrate action execution through a single frame owner; do not run a competing frame consumer.
