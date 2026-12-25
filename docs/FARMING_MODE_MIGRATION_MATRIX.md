# Farming Mode Migration Matrix

Source reviewed: `steve1316/granblue-automation-android`, default branch source files under `android/app/src/main/java/com/steve1316/granblue_automation_android/bot/game_modes/`.

This matrix records the first pass over all 13 mode classes. It identifies the visible responsibilities from method names and template usage; it is not yet a full behavioral specification. Each mode still needs a complete read-through of navigation, preconditions, retries, results, and error exits before implementation.

| Mode | Legacy file | Main workflow areas observed | Initial migration note |
|---|---|---|---|
| Quest | `Quest.kt` | Multi-world/Skydom navigation, chapter/episode selection, mission selection, combat, loot | Complex map navigation; likely later migration after common quest navigation abstractions exist |
| Special | `Special.kt` | Limited-time quest navigation, Dimensional Halo detection, combat, Nightmare handling | Share limited-time quest primitives with Event/Xeno where behavior is genuinely common |
| Coop | `Coop.kt` | Coop room/category selection, mission selection, room/party setup, combat, participant handling | Requires distinct multiplayer-room and leave/cleanup state handling |
| Raid | `Raid.kt` | Join room, room-code entry, joined-raid cleanup, combat | External room discovery dependency currently couples Raid to Twitter; define provider interface or defer external discovery |
| Event | `Event.kt` | Event quest/raid selection, token drawbox navigation, Nightmare detection, combat | Keep token drawbox as an Event sub-workflow/configuration rather than a separate top-level engine |
| Dread Barrage | `DreadBarrage.kt` | Dread Barrage navigation/resume, battle loop, combat | Mode-specific battle selection; validate resume behavior and progression |
| Rise of the Beasts | `ROTB.kt` | ROTB event navigation, battle selection, Extreme+ detection, combat | Has multiple battle/raid types and Nightmare-related path |
| Guild Wars | `GuildWars.kt` | Guild Wars meat/Nightmare selection, battle start, combat | Event-window-specific navigation and mission availability need explicit failure states |
| Proving Grounds | `ProvingGrounds.kt` | Mission selection, multi-battle progression, chest/loot completion | Multi-battle flow requires stage-index and completion tracking |
| Xeno Clash | `XenoClash.kt` | Limited-time quest navigation, Xeno mission selection, Nightmare detection, combat | Shares some limited-time quest entry concepts; validate current event screen differences |
| Arcarum | `Arcarum.kt` | Expedition/map selection, node/action decisions, boss detection, combat | More than a normal quest loop; model as a route/action state machine |
| Arcarum Sandbox | `ArcarumSandbox.kt` | Zone/mission navigation, position reset, AAP refill, boss, gold chest, defender battles | Complex independent progression state; do not force into simple quest abstractions |
| Generic | `Generic.kt` | Minimal generic start/combat/result flow | Candidate for the first farming-mode vertical slice, subject to full review and testability |

## Observed cross-cutting behavior

- Most modes call the shared `Game` helpers and `CombatMode` rather than owning capture/input logic.
- Multiple event-like modes have optional Nightmare or special-battle paths.
- Coop has participant/room cleanup behavior that is not interchangeable with solo modes.
- Arcarum and Arcarum Sandbox have unique map/route/zone progression and should not be reduced to a generic quest selector.
- Raid has a room-joining workflow and currently depends on Twitter room discovery elsewhere in the coordinator.
- Proving Grounds has a multi-battle progression path.
- Several modes use shared result collection and `play_again` flows, but the exact completion conditions differ.

## Migration order proposal

This is a proposed implementation order based on architectural isolation and workflow complexity, not a statement of feature priority:

1. **Generic** — smallest candidate for proving the end-to-end capture → recognize → input → combat → result pipeline.
2. **Quest** — establishes reusable solo mission navigation patterns.
3. **Special / Event / Xeno Clash / ROTB** — migrate after shared limited-time/event navigation patterns are proven, without assuming their flows are identical.
4. **Guild Wars / Dread Barrage / Proving Grounds** — specialized event progression and battle sequencing.
5. **Coop** — dedicated multiplayer room and participant lifecycle.
6. **Raid** — room discovery/provider boundary and raid-specific cleanup.
7. **Arcarum / Arcarum Sandbox** — specialized route/zone state machines.

The order can change after the full source review or user priorities.

## Required completion record for each mode

Before marking a mode migrated, record:

- Entry conditions and expected starting screen.
- Navigation steps and screen-state evidence for each transition.
- Required configuration and validation.
- Template/OCR dependencies and calibration needs.
- Combat script selection and override rules.
- Result/loot completion conditions.
- Retryable and unrecoverable errors.
- Pause, resume, cancellation, and stop behavior.
- Representative screenshot/test fixtures.
- End-to-end test evidence on a supported device or emulator.

## Current status

All 13 source files have had a first-pass structural scan (file length, method inventory, and literal template references). Detailed behavioral audits remain open. No legacy source or image assets have been copied into this project.
