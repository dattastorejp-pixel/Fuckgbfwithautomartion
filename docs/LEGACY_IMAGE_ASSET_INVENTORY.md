# Legacy Image Asset Inventory

Source: default branch tree of `steve1316/granblue-automation-android`.

## Inventory snapshot

The repository tree contained 954 tracked files, including 864 image files with extensions `.webp`, `.png`, `.jpg`, or `.jpeg`.

Image counts by asset folder:

| Folder | Count | Apparent purpose |
|---|---:|---|
| `buttons/` | 246 | UI controls and screen-state templates |
| `headers/` | 89 | Header/title/screen recognition |
| `items/` | 446 | Item-drop recognition |
| `summons/` | 28 | Summon image recognition |
| `readme_assets/` | 1 | Documentation image |
| Root of assets | 54 | Miscellaneous app/vision images |
| **Total** | **864** | |

These counts are a repository-tree snapshot, not a validation that each image is still accurate for the current game UI.

Examples in the button set include:
- Combat controls: Attack, Back, Reload, Full Auto, Semi Auto, Summon.
- Shared navigation: Home, Quest, Event, Special, Raid, Coop.
- Mode-specific controls: Arcarum nodes/chests, Guild Wars, ROTB, Dread Barrage, Proving Grounds, Xeno.
- Result and popup states: Play Again, Next, OK, Cancel, loot/results templates.

## Migration decision

- Do not copy these image files into the new repository until the rights/permission question is resolved.
- Preserve the legacy template names as an audit reference only.
- Build a template registry that separates semantic ID, image resource, matching region, scale/calibration profile, confidence threshold, and supported screen states.
- Add provenance/version metadata for every future template.
- Do not infer current UI correctness from the fact that a template existed in the 2023-era repository.
- Start with synthetic/test fixtures and user-provided or permission-cleared screenshots/assets; validate every template against the current game UI before shipping it.

## Next audit steps

- [ ] Compare code references against the 246 button templates and identify unused templates.
- [ ] Identify which of the 446 item templates are referenced by loot counting.
- [ ] Group headers by mode and screen-state purpose.
- [ ] Identify the 28 summon templates and how they map to summon selection.
- [ ] Resolve reuse rights before migrating any legacy image asset.

## Current status

The repository-wide image count and top-level folder distribution have been recorded. No images have been copied or reused.
