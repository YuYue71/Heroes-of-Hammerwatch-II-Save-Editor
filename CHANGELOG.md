# Changelog

## v0.5.1

- Use signed INT32 type maxima for mastery, item and upgrade levels, removing the previous editor caps.
- Identify all eleven weapon masteries by matching the supplied full-allocation save with installed definitions and independently matching equipment hashes.
- Allow all eleven known weapon masteries to be allocated to characters, including previously unlearned ones.
- Add Common, Uncommon, Rare and Epic quality selection for existing and copied equipment, preserving modifiers.
- Explain the distinction between stored type range and actual game behavior; legendary/special item conversions remain unsupported.

## v0.5.0

- Add mastery allocation using IDs verified in the loaded save, including cross-character allocation. Keep unconfirmed names as IDs and do not claim a complete skill point budget.
- Add equipment views for saved backpacks, equipped slots and stash tabs. Copy valid existing equipment into backpacks or stash tabs, preserving identifiers, colors and modifiers.
- Add item level and upgrade level editing, with a 0-50 upgrade bound.
- Add editing of recognized shared chapel donation balances.
- Support reversible container edits, subsequent scalar edits inside appended items, bilingual controls and source-preserving export.
- Do not bundle game assets, private saves or a guessed item/mastery catalog.

## v0.4.0

- Add an instant Traditional Chinese / English interface switch.
- Localize navigation, class labels, fields, review dialogs, validation messages, and import guidance.
- Preserve the active character, tab, search query, and pending edits while switching.
- Remember the interface language across launches and changing localhost ports.
- Update bilingual documentation and portable/source release packages.

## v0.3.0

- Translate class and specialization labels into Traditional Chinese.
- Discover the latest modified rotation file per local or Steam save profile.
- Keep directories and Steam accounts separate, with source filenames and modification times visible.
- Export a single numerically named HPS file instead of a ZIP of edited data and backups.
- Add local replacement and Steam synchronization guidance.
- Prepare bilingual GitHub documentation and source/portable packages. The public portable package uses a dedicated Eclipse Temurin 17 runtime.

## v0.2.2

- Preserve saved adventure sections when editing characters.
- Separate allocated points, bonus sources, accomplishment rewards, and remaining attribute points.

## v0.2.1

- Support H2SV v3 initial saves and absent town data.
- Keep initial ID 0 records read-only.

## v0.2.0

- Introduce the Java OOP backend and local HTML editing interface.
- Support tested H2SV v2/v4 structures, typed values, review, undo, and validated export.
