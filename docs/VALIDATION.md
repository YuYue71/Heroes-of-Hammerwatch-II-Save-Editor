# 驗證紀錄 / Validation

## v0.5.1 type maxima, mastery identification and quality

Recorded on 2026-12-08, Asia/Taipei.

- 82 new checks passed on the supplied full-allocation rotation save. All eleven saved IDs match the named weapon definitions through an independent MurmurHash3 computation. Mastery allocation, item copies and subsequent edits retain exact INT32 maximum values through HPS export and reread. All four supported qualities roundtrip; overflowing levels, negative mastery levels and unsupported quality 16 are rejected without partial mutation. Full reset restores the source byte for byte.
- 138 progression regression checks passed on the same save, including unrelated data, adventure preservation, container revert, donation values and stale revisions. The previous test's rejected upgrade case now uses -1 because 51 is intentionally allowed.
- Browser interaction verified all eleven Chinese mastery names, entering and applying the INT32 maximum in mastery and copy forms, copying Epic equipment, changing an existing equipped item's quality, language switching with the quality draft retained, exact values in change review and full reset. No captured console errors or horizontal overflow were observed.
- The base supplied save contains one mastery; the newer rotation contains all eleven. Identification does not rely on click order. Two independently identified existing equipment IDs match the same hash algorithm and seed.
- 29 authenticated API checks passed using the packaged runtime, including exact maximum item/upgrade levels, Epic copies, type overflow and invalid quality rejection, reset and source preservation.
- Java compilation, Windows app-image packaging, JavaScript syntax and eight localization checks passed. Edited saves were not loaded in-game; the game's handling of extreme levels remains distinct from storage correctness. Quality changes preserve modifier bytes and do not manufacture additional modifiers. Legendary and special item conversion is unsupported.


## v0.5.0 progression editing

Recorded on 2026-12-08, Asia/Taipei.

- 688 progression checks passed on three supplied played-save samples. These exercise repeated appends into every recognized backpack/stash destination, edits of appended items, copying equipment while preserving identifiers/colors/modifier bytes, mastery allocation across characters, all seven recognized donation balances, rejected values, stale revisions, container undo, full reset, exported checksums, unrelated compressed blocks and adventure preservation. Counts include repeated byte-preservation checks, not 688 independent scenarios.
- 724 existing played-save checks passed across 33 valid-checksum saves and 12 adventure segments; one checksum-invalid save remained read-only. Uninitialized records without a saved class are checked for an unavailable point summary rather than treated as complete heroes.
- The legacy v2 sample passed 9665 checks. Unchanged-leaf comparisons use immutable source-node offsets, because edited nodes now expose effective offsets after container additions.
- 27 API checks passed using the Windows package's bundled Java runtime, including copy, subsequent item editing, mastery allocation, donation edits, export, reset, malformed values, protected identifiers, revision checks, token rejection and invalid-checksum read-only behavior.
- Browser interaction verified donation drafts, stash count increasing from 42 to 43 after a copy, copied item level/upgrade values in change review, adding a known mastery to another hero, Chinese/English switching and full reset. No captured console errors or horizontal overflow were observed in the inspected desktop view.
- Java compilation, Windows app-image packaging, JavaScript syntax and the eight localization checks passed.

These checks verify serialization and interface behavior. The edited outputs have not been loaded in-game. Mastery IDs/names and equipment catalog coverage are limited to verified existing save records; arbitrary item generation, modifier combinations, point-budget parity, mods and Steam resynchronization are not certified. Game scripts and private research/test data are excluded from the source and portable packages.


## v0.4.0 interface language

Recorded on 2026-12-08, Asia/Taipei.

- JavaScript syntax checks passed for app.js and i18n.js.
- Nine Java preference checks passed, including fresh-instance restoration, invalid values, malformed files, and reporting failed persistence while retaining the current session language.
- Browser checks passed for Chinese/English navigation, resource and character fields, attribute summaries, field search, change review, and shutdown messages.
- Switching preserved the active character, selected tab, search query, and a pending character-name edit containing both Chinese and English. Save-provided text remained unchanged.
- Browser console error checks and the inspected desktop layout showed no error or horizontal overflow.

## v0.3.0 application checks

Recorded on 2026-12-08, Asia/Taipei.

- 14 catalog/export checks passed: timestamps rather than rotation numbers, refresh before open, timestamp ties, separate sources, .bak exclusion, numeric names, invalid catalog IDs, direct HPS output, and unchanged source files.
- 21 API checks passed using actual local and Steam Cloud copies. The Windows portable package also passed those checks using its bundled runtime before this release packaging pass.
- Three legacy v2/v4 samples passed 32,585 checks. Most checks compare unchanged leaf bytes and are not independent user scenarios.
- Earlier adventure support was verified on 29 valid-checksum saves containing 14 adventure segments. Edited character data retained those adventure bytes unchanged. One checksum-invalid sample stayed read-only.
- The v3 initial-save case has an absent town block and a read-only initial ID 0 record.
- Browser checks covered discovery, rescanning, local and Steam selection, Chinese class labels, numeric HPS download, installation guidance, and service shutdown. No console error or horizontal overflow was found during that check.

## Scope

Save format round trips and exported checksums were verified. Exported saves have not been loaded in-game as part of these checks, and Steam Cloud resynchronization has not been verified. Modification times do not prove the game's selection order. Arbitrary versions, mods, and parameter combinations are not certified.

Test saves, account identifiers, machine-specific paths, and test exports are excluded from the repository and release archives.

## Public release packaging

The source package was built offline with the included build.ps1 and package-windows.ps1 using Eclipse Temurin 17.0.20.1+1. The resulting Windows x64 app-image passed 21 API checks covering real local and Steam save copies, authenticated discovery, edits, direct HPS export, source preservation, and shutdown. Only task-generated build outputs were then removed from the source folder.

Both release ZIP files were checked for archive integrity and required files. No player saves or game assets are included.

## v0.4.0 packaged verification

The Windows portable build restored English from the previous process after restarting on a different localhost port. Switching back to Chinese succeeded. Eleven authenticated preference API checks and the existing 21 local/Steam save API checks passed using the bundled runtime. Eight Node localization checks passed, including parameter values containing Chinese and template-like text. No user save files or real user preference files were modified by these checks.
