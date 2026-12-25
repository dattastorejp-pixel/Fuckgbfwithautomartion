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


## 5. Second-pass behavioral observations

The following are additional source-derived details from navigation/start methods. They make the migration requirements more concrete but do not replace runtime testing with representative screenshots.

- **Quest:** Supports multiple Skydoms and page-specific island navigation, episode selection, chapter-node selection, map/mission templates, and a play-again loop. It contains map/world-specific navigation branches and screen-relative arrow/node taps. Replace with data-driven route definitions and recognized map controls; do not port raw offsets without calibration.
- **Special:** Supports multiple round buttons and a Dimensional Halo/Nightmare path with its own summon, party, and combat-script overrides. Preserve the override relationship and ensure the normal run and Nightmare run are tracked as distinct sub-jobs.
- **Coop:** Navigates Coop difficulty/mission categories, hosts a room, posts to crew chat, selects a party, starts the room, and handles daily-mission popups. It also has a first-run path for a no-support-summon screen. Model room creation, room membership, start, completion, and room exit as explicit states.
- **Raid:** Enters the Raid menu, can enter a room ID through AccessibilityService text paste, handles joined raids and room cleanup, and optionally uses a no-timeout configuration. Decouple room discovery from execution; make room code entry a validated input provider, and avoid any mandatory Twitter integration.
- **Event:** Has normal event quest/raid navigation and a Token Drawbox workflow, configurable event-banner selection, category selection, and Nightmare claim/combat handling. Treat the drawbox as a separate Event sub-workflow with its own completion target.
- **Dread Barrage:** Detects/resumes existing Dread Barrage quest runs and can loop through multiple play buttons. Resume state and current progression must be recognized, not inferred from a blind loop.
- **ROTB:** Has event-banner selection, Extreme and raid variants, Shenxian host handling, Rising Beasts Showdown, and optional Extreme+ Nightmare behavior. Validate the selected battle type before entering combat.
- **Guild Wars:** Selects event banner, meat/raid battle type, and Nightmare difficulty (including NM90/95/100/150 paths); handles missing Extreme+ unlock and exhausted host materials as explicit errors. Do not reproduce obsolete availability assumptions; detect options on screen.
- **Proving Grounds:** Has a multi-battle sequence, a separate summon-selection/start flow, next-battle transitions, chest opening, and a completion-loot screen. Use a persistent stage index and a distinct final-completion condition; intermediate loot is not job completion.
- **Xeno Clash:** Uses event-banner position selection and a Special-page Xeno path, with optional Nightmare handling and a configurable top-option selection. Keep selection policies explicit in the job configuration.
- **Arcarum:** Runs an expedition loop with node/action priorities, treasure/chest handling, party selection, CAPTCHA detection, boss-stop configuration, next-stage/checkpoint transitions, and explicit stop conditions for elemental damage/party restrictions. Model this as its own expedition state machine and preserve the safety stop for incompatible encounters.
- **Arcarum Sandbox:** Has zone-specific mission data, screen-relative coordinate offsets from the Home Menu button, defender battles, AAP refill, boss fights, gold-chest handling, and separate defender combat scripts/party selection. The mission map contains a substantial hardcoded coordinate table. Rebuild the catalogue as versioned data only after verifying its provenance and current validity; do not copy it blindly.
- **Generic:** Accepts several starting states: active combat, Coop room, or loot/play-again screen. This is a useful candidate for an early vertical slice because it exercises the core combat/result loop without a large navigation tree. It still requires careful start-state recognition and should not be treated as a general fallback for unknown screens.

## 6. Migration risks added from second pass

1. Several legacy modes use screen-relative or absolute coordinate offsets; these require calibration or visual target detection before safe migration.
2. Some modes have intermediate results and sub-runs (Nightmare, defender, multiple battle stages, drawbox) that cannot be represented by one boolean "mission complete" flag.
3. Some modes make account/resource actions such as AAP refills or hosting/starting raids. These must be explicit configuration and confirmation decisions, not accidental side effects of a generic retry.
4. Legacy CAPTCHA detection exists in Arcarum. The new system must stop and request user intervention rather than attempt to bypass CAPTCHA.
5. Raid discovery and Coop room hosting involve external/user-controlled state and require explicit provider/consent boundaries.
6. A mode should return a typed outcome and updated progress rather than mutate shared global counters directly.

