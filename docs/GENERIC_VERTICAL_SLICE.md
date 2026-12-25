# Generic Farming — First Vertical Slice Specification

## Why Generic comes first

The legacy Generic mode has three recognized entry screens and reuses the shared combat and loot workflows. It is a narrow way to validate the new automation foundation before building event and map navigation.

Legacy source reviewed:
`android/app/src/main/java/com/steve1316/granblue_automation_android/bot/game_modes/Generic.kt`

## 1. Supported entry states

The new mode accepts only these positively recognized screens:

| Entry state | Evidence | Initial action |
|---|---|---|
| Active combat | Attack control recognized | Start combat interpreter |
| Coop room | Coop Start control recognized | Start the Coop mission |
| Loot/results | Play Again control recognized | Check popups/AP, then prepare next mission |

If no state is recognized, the mode stops with an unknown-screen diagnostic. If multiple entry states are simultaneously detected, the mode stops with an ambiguous-screen diagnostic. It must not choose a path by branch order.

The pure `GenericStartStateResolver` and unit tests implement this first recognition boundary.

## 2. Flow details from legacy behavior

### Active combat entry

1. Confirm the Attack control is present.
2. Run the selected combat script.
3. If combat reports a successful result, collect loot.
4. Return control to the outer farming job loop.

### Coop room entry

1. Confirm the Coop Start control.
2. Start the room mission.
3. Wait for the battle transition.
4. Run the selected combat script.
5. Collect loot after a successful battle.
6. Return to the Coop room.
7. Detect and close the Coop daily-missions popup when present.
8. Return control to the outer job loop.

### Loot/results entry

1. Confirm and select Play Again.
2. Handle known popups.
3. Check AP eligibility.
4. Wait for the summon-selection screen.
5. Select the configured summon.
6. Confirm the mission start/skip-party action.
7. Run the combat script.
8. Collect loot after a successful battle.
9. Return control to the outer job loop.

## 3. New-engine requirements

- Every screen decision is based on a fresh screenshot frame and validated detector output.
- The entry resolver does not perform taps; action execution belongs to the automation coordinator.
- Every action has a postcondition. For example, selecting Play Again must lead to a recognized AP or summon-selection state.
- A missing summon, unavailable AP, or failed transition is a typed outcome, not an unbounded retry.
- Combat success, no-loot, wipe, timeout, and user-stop are distinct outcomes.
- Loot collection must be idempotent or guarded against duplicate claims.
- The outer job controller owns run counts and target progress; Generic does not mutate global counters.
- Coop room return is a distinct step and must not be attempted after an unknown combat outcome.
- Pause/stop requests are honored between actions and during waits.
- No API calls, premium-currency spending, or unrelated account mutations are part of this vertical slice.

## 4. Implementation sequence

1. Finish the vision frame/result contract.
2. Wire Generic start-state evidence to the pure resolver.
3. Implement a fake/test automation port so the mode can be tested without tapping a live game.
4. Implement active-combat path and result collection contract.
5. Implement Coop-room path and return-to-room contract.
6. Implement Play Again/results path.
7. Add state-transition tests for each path and all failure exits.
8. Only then perform controlled device testing with user-selected game state.

## 5. Completion criteria

Generic is not complete until:
- all three entry paths are covered by automated unit tests;
- ambiguous and unknown states produce no input actions;
- every transition has a tested success and failure result;
- stop/pause and timeout behavior are verified;
- at least one end-to-end device test exists for each supported path;
- no test or documentation claims that the app controls Granblue Fantasy before the input/capture services are implemented and verified.

## Current status

The entry-state resolver and its unit tests have been committed. The actual game-screen detector, automation port, combat integration, loot collection, and live execution paths are not implemented.


## 6. Initial detector implementation

The first OpenCV-backed detector is now present:
- `GenericStartScreenDetector` checks the Attack, Coop Start, and Play Again control templates.
- Matching runs on `Dispatchers.Default`, not the UI thread.
- A positive match, a valid negative match, and an unavailable/failed detector are distinct outcomes.
- Missing templates or matcher failures produce an `Incomplete` resolution. They are never silently treated as a negative match.
- Multiple positive controls still produce `Ambiguous`; no action is selected by branch order.
- The detector only returns evidence and a resolution. It does not dispatch gestures.

The template bitmaps are injected and are not yet bundled because upstream asset reuse rights remain unresolved. No game-screen detector can classify a real screen until permission-cleared template assets are supplied and calibrated.

Tests cover recognized entries, unknown/ambiguous screens, missing templates, and matcher failures. CI verification is tracked in the build baseline.


## 7. Capture-to-recognition pipeline

A bounded `VisionPipeline` now orchestrates the injected frame source, Generic detector, and OCR engine:
- consumes a latest-frame/conflated source;
- performs matching and OCR before emitting a single observation;
- carries frame timestamp, dimensions, and rotation through the result;
- recycles the transferred screenshot Bitmap on all normal/error/cancellation paths;
- applies a minimum processing interval and closes OCR clients when stopped.

This pipeline does not own or call AccessibilityService. It is not yet bound to the Android capture service lifecycle, and the template assets remain external/injected. The Generic mode still cannot execute farming actions.


CI verification for the detector, evidence resolver, and pipeline source:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51803629257

Unit tests and debug APK assembly passed, including the Generic missing-template and matcher-failure tests. This does not validate actual Granblue screen recognition; template assets and device testing remain open.


## 8. One-cycle Generic mode state machine

`farming/generic/GenericFarmingMode.kt` now implements the three documented entry paths behind a `GenericModePort`:
- Active combat → combat → loot collection.
- Coop room → start mission → combat → loot → return to room → close daily popup.
- Loot/results → Play Again → handle popups → check AP → select configured summon → start mission → combat → loot.

The mode:
- executes one cycle only; the outer farming job owns run counts and target progress;
- distinguishes AP unavailable from AP unknown;
- distinguishes victory, no-loot, wipe, timeout, user stop, unknown state, and failure;
- stops on the first failed/unknown transition;
- never returns to the Coop room after an unsuccessful or ambiguous combat outcome;
- has no retry loop and no direct Android input.

The port contract requires each transition to be verified against the expected next screen. Fake-port tests and CI unit tests pass in https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51804451760. No concrete Android game-control port is implemented.


## 9. Verified visual action primitive

A reusable `VerifiedVisualActionExecutor` is now in the vision layer. It locates a target template, dispatches one fresh-frame tap, and waits for a newer frame containing the expected postcondition template. It returns typed failures and never retries.

This is the intended primitive for a future concrete `GenericModePort`, but no Generic action catalog or game-specific template set is currently available. The state machine remains fake-port tested only.


### Generic template IDs

The adapter `GenericTemplateCatalog.kt` maps these app-private template IDs into the Generic detector:
- `generic.attack`
- `generic.coop_start`
- `generic.play_again`

Missing entries remain absent from the detector input and therefore resolve as UNAVAILABLE, not ABSENT. No default or guessed template images are generated.


CI verification for the Generic template catalog adapter:
https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51805442920

The adapter and existing Generic detection tests pass the project unit-test task and debug APK assembly. No real template crops have been imported or calibrated.
