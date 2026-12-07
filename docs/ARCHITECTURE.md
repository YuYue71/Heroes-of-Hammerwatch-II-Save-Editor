# Architecture

```text
HTML / CSS / JavaScript
          |
   localhost HTTP + JSON
          |
      EditorServer
          |
      EditorService ----- SaveCatalog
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

Only edited leaf byte ranges are replaced. Unchanged compressed blocks and adventure segments are retained. Edited blocks use valid LZ4 literal encoding and may grow. Export reparses the generated file and verifies its checksum, block data, and adventure preservation.

The application never writes to the selected save. Discovery accepts catalog IDs rather than arbitrary client paths. Each launch uses a random loopback port and token. There are no CDN assets, remote APIs, or telemetry.

Build with `build.ps1` using JDK 17 or later. The bundled Gson dependency is covered by its own license. Integration checks in `src/test` require caller-supplied saves and a separate scratch output directory; game saves are deliberately not included.

## Interface localization

`resources/web/i18n.js` owns the UI translation catalog and parameter interpolation. Static markup opts into translation through data attributes; dynamic UI explicitly translates labels and message templates. Save-provided names, paths, values, and internal field IDs are not translated. Language switching rerenders the current views without clearing pending edits.

`LanguagePreferences` stores zh/en under `%LOCALAPPDATA%/HoH2SaveEditor/preferences.properties` (or a user-home fallback). It is independent of the random HTTP origin. Writes use a temporary file and atomic replacement when supported. A failed write keeps the selected language for the current session and reports that persistence failed. The authenticated preferences endpoints do not change the save revision. `--preferences-dir` provides an isolated directory for integration checks.
