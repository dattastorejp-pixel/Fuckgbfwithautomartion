# Combat Script Compatibility Specification — Initial

Source reviewed: `CombatMode.kt` in the original Granblue Automation Android repository. This is a source-derived partial grammar, not yet a complete guarantee of every accepted script form. The legacy interpreter is permissive and uses substring matching in several branches; the new parser will intentionally validate exact command forms.

## 1. Script framing

- A configured script is a list of lines.
- Commands are lowercased before interpretation.
- Whole-line comments begin with `//` or `#`.
- Inline comments are stripped at the first `/` or `#`.
- Turn headers have the form `Turn N:` (the implementation extracts the integer after the first space and before the colon).
- Turn blocks are processed when the internal turn counter matches the header's turn number.
- A command can contain dot-separated subcommands, notably character skill chains, summon suffixes, and attack/wait suffixes.

New-engine decision: tokenize and parse the script into typed commands before any game action. Report malformed headers, unknown commands, invalid arguments, and unsupported combinations at validation time. Preserve comments and documented legacy syntax.

## 2. Commands observed in the legacy interpreter

| Command / form | Observed purpose | Migration treatment |
|---|---|---|
| `Turn N:` | Wait/advance until the requested turn | Preserve; validate positive integer and syntax |
| `Character1` through `Character4` | Select party member and execute following dot-separated skill chain | Preserve with typed character index |
| `useskill(1)` through `useskill(4)` | Activate selected character skill | Preserve; availability must be checked |
| `target(1)` through `target(6)` | Select target after a skill requiring a character target | Preserve only for verified targetable skill contexts |
| `targetenemy(1)` through `targetenemy(3)` | Select enemy target | Preserve; replace fixed coordinate offsets with calibrated target detection |
| `summon(1)` through `summon(6)` | Invoke selected summon slot | Preserve; use recognized slot locations, not device-specific hardcoded offsets |
| `quicksummon` | Use a quick-summon control if available | Preserve with explicit unavailable result |
| `usegreenpotion.target(N)` | Use Green Potion on character 1–4 | Preserve with inventory/target confirmation |
| `useclarityherb.target(N)` | Use Clarity Herb on character 1–4 | Preserve with inventory/target confirmation |
| `usebluepotion` | Use Blue Potion on party | Preserve with confirmation |
| `usefullelixir` | Use Full Elixir | Preserve with explicit consumable warning |
| `usesupportpotion` | Use Support Potion | Preserve with confirmation |
| `userevivalpotion` | Use Revival Potion | Preserve with explicit consumable warning |
| `requestbackup` | Request raid backup | Optional raid-only command |
| `tweetbackup` | Request backup via legacy Twitter path | Exclude from core; external provider integration deferred |
| `enablesemiauto` | Enable Semi Auto | Preserve as an explicit mode transition |
| `enablefullauto` | Enable Full Auto | Preserve as an explicit mode transition |
| `attack` | Attack and optionally wait for resolution | Preserve |
| `attackback` | Attack and use a back/navigation path | Preserve only after detailed behavior test |
| `back` | Return/back action and advance turn counter | Preserve with screen-state guard |
| `reload` | Reload after attack processing | Preserve only with bounded timeout and state validation |
| `end` | End current turn by attacking | Preserve |
| `wait(seconds)` | Wait for the requested number of seconds | Preserve with numeric bounds and cancellation support |
| `exit` | Leave combat and return home without retreating | Preserve as explicit user-authored exit |

### Dot-chained forms

Observed code supports the following patterns:

- Character skill chain: `Character1.useskill(1).useskill(2)`
- Character skill with target: `Character1.useskill(1).target(2)`
- Character skill followed by wait: `Character1.useskill(1).wait(2)`
- Skill chain with attack ending the turn: `Character1.useskill(1).attack`
- Summon with optional wait and attack suffixes: summon command may contain dot-separated `wait(...)` and `attack` components.
- Attack with optional wait suffix: `attack.wait(...)`

These examples reflect observed parser structure. Validate exact ordering and all edge cases with representative legacy scripts before treating them as a stable public grammar.

## 3. Important semantic behavior

- The combat engine tracks both the observed turn and the script's requested turn.
- If the script requests a later turn, the legacy engine processes intermediate turns automatically.
- The engine detects party wipes, dialog popups, raid timeout, no-loot cases, EXP results, loot results, and battle-concluded screens.
- After the script ends, the legacy engine normally attempts Full Auto (or Semi Auto fallback) and continues until a terminal battle state; an explicit manual attack/reload mode changes this behavior.
- Summon animation handling includes a fixed wait in the legacy implementation.
- Healing items are recognized through a hardcoded command list.
- Enemy targeting and skill/summon slot taps use device/form-factor-specific coordinate offsets relative to the Attack button. This is a major migration risk.

## 4. Terminal outcomes observed

Legacy internal outcomes distinguish:
- Non-success/stop: `Time Exceeded`, `No Loot`.
- Success: `Battle Concluded`, `Exp Gained`, `Loot Collected`.

The new engine should use a typed result model, not exception message strings, for example:
`Completed(resultKind)`, `Stopped(reason)`, `RecoverableFailure(reason)`, and `FatalFailure(reason)`.

## 5. Compatibility and safety requirements

- Parse the entire script before starting combat.
- Never treat an unknown command as a successful no-op.
- Validate character indexes, skill indexes, target indexes, summon slots, and wait durations.
- Require explicit script intent for consumable items and make consumable commands visible in the preview.
- Do not automatically spend premium currency or perform unrelated account actions.
- Make every wait interruptible by pause/stop and cap individual waits.
- Require fresh screen recognition before consequential taps.
- Record the script line/command responsible for a failure.
- Keep a legacy parser test corpus and document every intentional behavior change.

## 6. Source issue to resolve

In the legacy out-of-turn command handling branch, `enablefullauto` appears to evaluate the `fullAuto` property instead of invoking `enableFullAuto()`. The in-turn branch does invoke the method. This appears to be a likely bug, but the migration should add a regression test and adopt the intended explicit command semantics rather than reproduce a silent no-op.

## 7. Still open

- Extract the complete skill targeting behavior for all supported target types.
- Extract all summon suffix combinations and quick-summon conditions.
- Inspect backup/Twitter behavior and define the supported Raid integration boundary.
- Review real user scripts, if available, for compatibility coverage.
- Validate timing assumptions and battle-result screen detection against current game screenshots.

## Current status

Initial command forms and major semantics were extracted from the original interpreter. This document is a compatibility baseline for the new parser, not a final public scripting manual.


## 8. Second-pass detailed execution audit

### Turn synchronization

The inspected `startTurn()` parses `turn N:` by taking the integer after the first space and before the colon. If the current observed turn differs, it repeatedly calls the incorrect-turn processing flow until the requested turn is reached or a terminal condition is raised. Thus a turn header is an active synchronization directive, not merely a label.

The new interpreter must model this explicitly as a wait-for-turn transition. It must not silently discard future-turn commands or use an unbounded loop.

### End-turn and manual actions

- `end` calls the end-turn flow, performs reload-after-attack handling, waits for the next Attack-ready state, then increments the internal turn.
- `attackback` attacks, waits for the Cancel control to disappear, uses Back without incrementing there, then increments the turn separately.
- `back` looks for the in-battle Back control, waits for Attack-ready, and increments the turn by default.
- `reload` starts an attack, waits for Cancel to disappear (or times out), then reloads.
- The manual loop repeatedly checks terminal state, clicks Next when available, attacks, handles reload, and waits for the next Attack-ready state.
- The auto loop checks terminal/wipe/raid conditions, handles Next and reload transitions, and re-enables Semi/Full Auto when necessary.

The new engine should express these as state transitions with explicit postconditions. A click dispatch completing is not enough to increment the turn.

### Skill targeting details

- Character selection is limited to slots 1–4.
- Skill selection supports slots 1–4.
- Skill target selection supports target slots 1–6.
- Legacy selection uses form-factor-specific offsets from the Attack or target-dialog location.
- If a skill is sealed/unusable, the legacy code cancels the selection.
- If a skill requires a target but the target dialog is not recognized, the legacy code may wait or cancel.

**Migration:** Preserve slot ranges and intent, but replace every offset with fresh visual detections of the skill and target controls. Require a recognized target dialog and an in-bounds fresh target before dispatch.

### Summon details

- Normal summon slots are 1–6.
- Legacy selection opens the summon panel, attempts the chosen slot up to three times, checks for summon details, confirms with OK, and waits a fixed animation delay.
- If restricted, it cancels/backtracks.
- `quicksummon` has no slot argument in the inspected implementation. It tries either quick-summon control when the not-ready marker is absent.
- Both summon forms support optional dot-suffixed `wait(...)` and `attack` behavior.

**Migration:** Keep the slot range and quick-summon intent; replace coordinate tables and fixed animation waits with recognized panel/confirmation/result states and bounded timeouts.

### Healing-item details

Verified commands:
- `usegreenpotion.target(1..4)`
- `useclarityherb.target(1..4)`
- `usebluepotion`
- `usefullelixir`
- `usesupportpotion`
- `userevivalpotion`

Green Potion and Clarity Herb require a character target. Blue Potion and Support Potion target the party; Full Elixir and Revival Potion apply party-wide effects. The legacy implementation has fragile indexing when a target suffix is absent and uses item image positions for Blue/Support Potion.

**Migration:** Validate target suffixes before execution. Show every consumable in the script preview and require explicit user authorization for the script/job. Do not silently choose a target or consume an item when the command is malformed.

### Auto-mode semantics

- `enablesemiauto` checks if Semi Auto is already enabled; otherwise it attacks once and attempts to enable Semi Auto, falling back to Full Auto.
- `enablefullauto` attempts Full Auto and falls back to Semi Auto.
- The out-of-turn handler's `enablefullauto` branch still appears to be a no-op property read, while the in-turn branch calls the method.

**Migration:** Use a typed `AutoMode` command and report the actual mode activated. Whether fallback is allowed should be an explicit policy, not a hidden side effect.

### Wait parsing and sleep prevention

The legacy wait handler splits a command on dots, then reconstructs a decimal number from adjacent pieces (e.g. `wait(1.5)`). It also uses fallback delays for parse errors. The new parser should parse durations directly, reject malformed values, apply a configurable upper bound, and make waits pause/stop-aware.

The legacy auto loop sends periodic blind swipes to prevent the Android device sleeping. Do not port these swipes. Use a user-visible keep-screen-on/foreground policy where appropriate; game input must never be used as a screen-wake workaround.

## 9. Revised audit status

Completed in source review:
- [x] Core turn synchronization and end-turn behavior.
- [x] Character, skill, ally target, enemy target, summon, and quick-summon slot ranges.
- [x] Healing-item command names and target requirements.
- [x] Auto-mode fallback behavior and apparent out-of-turn Full Auto bug.
- [x] Manual/auto loops and legacy blind-swipe sleep prevention.
- [x] Wait parser's decimal splitting workaround.

Still open:
- [ ] Build a compatibility test corpus from real user scripts, if available.
- [ ] Verify all battle-end and wipe templates against current screenshots.
- [ ] Inspect backup/Twitter implementation as a separate integration boundary.
- [ ] Define explicit, user-visible policies for consumables and auto-mode fallback.
- [ ] Implement the new typed parser and interpreter; no live combat execution exists yet.


## 9. Initial strict parser implementation

A pure Kotlin parser is now implemented in:
- `combat/CombatScriptModels.kt`
- `combat/CombatScriptParser.kt`

It parses the audited command families into typed commands without performing any input:
- turn headers;
- Character1–4 skill chains, target suffixes, optional wait/attack suffixes;
- summon slots 1–6 with optional wait/attack suffixes;
- enemy target slots 1–3;
- Green Potion and Clarity Herb target slots 1–4;
- Blue Potion, Full Elixir, Support Potion, Revival Potion;
- quick summon, backup commands, Semi/Full Auto;
- attack, attack-wait, attackback, back, reload, manual attack/reload loop, end, wait, and exit.

The parser:
- matches exact tokens (no substring command matching);
- strips the documented comment forms;
- tokenizes dot chains without splitting decimal wait values;
- validates slot ranges and positive finite waits;
- caps each wait at 300 seconds by default (configurable through `CombatScriptLimits`);
- caps script lines and command count;
- accumulates line-numbered diagnostics and returns no executable script if any parse error exists.

`tweetbackup` is represented as a typed command only; its external Twitter integration remains deferred. Parsing does not prove that a command is safe or currently available on screen. A separate validator and interpreter must enforce screen-state, consumable, and action preconditions before execution.

CI verification: parser and validator compile, their unit tests pass, and the debug APK assembles in https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51803629257.


### Static command policy validator

`combat/CombatScriptValidator.kt` adds a separate validation pass:
- Consumables are rejected unless the caller explicitly sets `allowConsumables=true` after the user's script/job authorization.
- `requestbackup` is accepted only for Raid workflows with an available backup provider.
- `tweetbackup` is always rejected while the Twitter integration remains deferred.

This validator does not inspect live battle state and does not authorize taps. The future interpreter must still require fresh detections and verify every action's postcondition.


### Gated interpreter and execution-port contract

The first typed interpreter now exists in `combat/CombatScriptInterpreter.kt`:
- validates the entire script before making any port call;
- routes turn headers to an explicit bounded turn-wait operation;
- routes waits through a pause/stop-aware execution gate;
- dispatches all other typed commands through an injected execution port;
- stops on timeout, unknown screen state, recoverable failure, fatal failure, or user stop;
- never retries an ambiguous action automatically.

The port contract explicitly requires a verified postcondition before returning `Verified`; Android gesture completion alone is insufficient. No concrete game-control port is implemented, so this interpreter currently cannot tap or control Granblue Fantasy. Fake-port tests cover ordering and fail-closed outcomes. CI unit tests and debug APK assembly passed with this interpreter in https://github.com/dattastorejp-pixel/Fuckgbfwithautomartion/actions/runs/51804052488.
