# 驗證紀錄 / Validation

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
