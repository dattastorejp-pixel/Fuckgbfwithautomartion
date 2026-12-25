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
