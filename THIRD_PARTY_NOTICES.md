# Third-party components

The MIT license covers original project code only. Keep third-party notices with redistributed components.

## Gson 2.11.0

- License: Apache License 2.0.
- Included binary: `lib/gson-2.11.0.jar` in source, `app/lib/gson-2.11.0.jar` in the portable release.
- License copy: `licenses/GSON-LICENSE.txt`.
- Upstream source: https://github.com/google/gson/tree/gson-parent-2.11.0

## Eclipse Temurin 17 runtime

- Portable release only; not included in the project source archive.
- Build: Temurin-17.0.20.1+1, Windows x64, as recorded in the installed JDK metadata.
- Runtime image generated with jlink from the installed Eclipse Adoptium JDK. Java implementation source was not changed.
- Modules requested: java.base, java.desktop, jdk.httpserver, java.logging, java.sql. Their required modules are included automatically.
- License: GPL version 2 with the Classpath Exception, plus component-specific terms in `runtime/legal/`.
- Notices: `runtime/NOTICE`, `runtime/legal/`, and `licenses/TEMURIN-JDK-RELEASE.txt`.
- Upstream project and source: https://github.com/adoptium/jdk17u and https://github.com/adoptium/temurin-build
- Source revision recorded by the supplied JDK: `79597447bd94`.
- Distribution and source releases: https://github.com/adoptium/temurin17-binaries/releases
- License explanation: https://adoptium.net/docs/faq

The portable package retains the runtime's license files. The application source archive is the source of this editor, not the source of the third-party JDK.

## Game resources

No game assets, game executable, or player saves are distributed. Installed game rules may be read at runtime and remain the property of their respective owners.
