# Architecture

```text
HTML / CSS / JavaScript
          |
   localhost HTTP + JSON
          |
      EditorServer
          |
      EditorService ----- SaveCatalog / ProgressionEditor
          |              LocalGameRules
      HpsSaveCodec
       /       \
SValueCodec   CompressionCodec
                    |
              Lz4BlockCodec
```

- `model`: immutable source data, typed nodes, save blocks, heroes, and preserved adventure snapshots.
- `format`: bounds checking, UTF-8 strings, H2SV containers, SValue encoding, LZ4 blocks, and checksum verification.
- `service`: edit transactions, revision checks, filesystem discovery, installed accomplishment rules, and HPS export.
- `web`: loopback HTTP, session tokens, Host/Origin validation, and static resources.
- `resources/web`: Traditional Chinese UI and browser interaction. Save parsing stays in Java.

Scalar edits replace leaf byte ranges. Item additions replace the existing destination array, copying each untouched child byte range exactly. SaveBlock exposes the effective decoded tree after edits, retains the immutable source and groups subsequent edits under their replaced container. Container replacement validates the whole block and rolls back if validation fails. Undo restores the source container. Unchanged compressed blocks and adventure segments are retained. Edited blocks use valid LZ4 literal encoding and may grow. Export reparses the generated file and verifies its checksum, block data, and adventure preservation.

The application never writes to the selected save. Discovery accepts catalog IDs rather than arbitrary client paths. Each launch uses a random loopback port and token. There are no CDN assets, remote APIs, or telemetry.

Build with `build.ps1` using JDK 17 or later. The bundled Gson dependency is covered by its own license. Integration checks in `src/test` require caller-supplied saves and a separate scratch output directory; game saves are deliberately not included.

## Interface localization

`resources/web/i18n.js` owns the UI translation catalog and parameter interpolation. Static markup opts into translation through data attributes; dynamic UI explicitly translates labels and message templates. Save-provided names, paths, values, and internal field IDs are not translated. Language switching rerenders the current views without clearing pending edits.

`LanguagePreferences` stores zh/en under `%LOCALAPPDATA%/HoH2SaveEditor/preferences.properties` (or a user-home fallback). It is independent of the random HTTP origin. Writes use a temporary file and atomic replacement when supported. A failed write keeps the selected language for the current session and reports that persistence failed. The authenticated preferences endpoints do not change the save revision. `--preferences-dir` provides an isolated directory for integration checks.

## Progression editing

ProgressionEditor derives typed views from the save. Equipment records follow the installed game scripts: quality, base ID, intensity, item level, upgrade level, two colors, then modifier IDs. Recognized common/uncommon/rare/epic records can be copied; no hash/name mapping or arbitrary item definitions are invented. Equipped slots are sources and can have levels edited, but new items are appended only to verified backpack or stash arrays. Each container has an editor limit of 1000 items.

Masteries are integer triples (ID, level, reserved). New allocations accept any of the eleven verified IDs in MasteryCatalog or an ID already present on a saved character. Unknown IDs are shown honestly, and reserved fields are preserved. Chapel balances are the current INT64 value in recognized five-element town statistic records. Non-gold amounts are bounded to signed INT32 as their installed statistic definitions specify; gold uses signed INT64. Neither operation simulates spending resources or awarding additional point sources.

Authenticated POST /api/copy-item and /api/mastery require the current revision. /api/apply validates recognized progression fields, and item/mastery identifiers are read-only in the field browser. New-item form inputs survive view/language changes but become actual save edits only when the copy button is pressed.

## v0.5.1 type ranges, quality and identification

Mastery and upgrade/additional levels accept nonnegative signed INT32 values; item levels accept positive signed INT32 values. No artificial upper cap remains. The JSON transport rejects fractional and overflowing integers. This does not certify game arithmetic or behavior at the type limit. The installed Equipment.Finalize script has special handling above upgrade level 50, and its legendary branch clears modifiers and sets invalid item levels.

Quality is editable at item array index 0, restricted to the normal 1/2/4/8 qualities. It preserves all existing modifier bytes and does not manufacture new modifiers. /api/copy-item accepts optional quality; absent or null preserves the template quality for compatibility.

The newer supplied rotation save contains all eleven weapon mastery IDs, while its base save contains one. Mapping was established by a complete-set match to the installed weapon_masteries definitions: MurmurHash3 x86_32 with seed 0xf808409c. Independent existing equipment IDs matched the same algorithm. Mapping does not depend on the order the user clicked skills. No game source or private save is distributed.
