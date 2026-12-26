# NavPlay Rust Desktop Runtime (Experimental)

This directory is the isolated Rust desktop rewrite workstream. It does **not**
replace the current Compose Desktop application or claim feature parity yet.

## Why it is isolated

The current production desktop app is Kotlin Multiplatform + Compose Desktop
(JVM 17), packaged as Windows EXE/MSI from `composeApp/build.gradle.kts`.
Replacing its entry point before porting playback, accounts, catalogs, addons,
downloads, settings and other app services would break users. The current
Compose app therefore remains untouched and remains the production build.

## Current implementation

- A separately buildable Rust executable using the pinned upstream
  `rust-glass` v0.5.0 release commit.
- A real rust-glass GPU-rendered window and glass panel.
- A Windows-only DWM adapter that requests the Mica system backdrop for the
  long-lived main window using `DWMWA_SYSTEMBACKDROP_TYPE`.
- Graceful fallback when DWM does not support the requested backdrop.
- Windows CI that formats, tests, compiles and publishes the preview EXE.

Mica is only the native foundation material. The custom refractive, liquid
controls are rendered by rust-glass. Windows documents Mica as a performant
foundation for app windows; Acrylic is intended for transient surfaces.

## Build locally

Install Rust 1.90 or newer, then:

```powershell
cd desktop-rs
cargo fmt --check
cargo test
cargo run --release
cargo build --release
```

The executable is written to `desktop-rs/target/release/NavPlay-Rust-Preview.exe`.

## Rewrite contract: no feature regressions

The Rust preview is not a replacement until every production capability has a
real implementation and automated/manual parity evidence. Do not create
non-functional placeholder screens to satisfy the checklist.

Required parity gates before switching the default desktop distribution:

1. Authentication, account/session persistence and profile management.
2. Home/catalog discovery, metadata, posters, search, filters and pagination.
3. Stremio addon installation, manifests, catalogs, metadata, streams and
   subtitle sources.
4. Playback using the existing supported engine capabilities, including
   MPV/VLC paths where available, track selection, subtitles, seeking,
   playback state and error recovery.
5. Downloads, pause/resume, persistence, queue management and file lifecycle.
6. Library, watch history, favorites, progress synchronization and deep links.
7. Settings, themes, accessibility, keyboard shortcuts and window behavior.
8. Debrid integrations, sports/live catalog functionality and other currently
   shipped desktop-visible features.
9. Update delivery, crash reporting, diagnostics and installer/uninstaller
   behavior.

## Planned migration sequence

- **Phase 0 (this branch):** isolated rust-glass runtime, Windows Mica adapter,
  Windows CI and packaging smoke test.
- **Phase 1:** inventory every desktop-visible feature and define Rust domain
  interfaces plus persistence/API compatibility tests.
- **Phase 2:** port domain/network services and validate them against fixtures
  captured from the current app.
- **Phase 3:** port the desktop UI feature-by-feature to rust-glass; retain the
  Compose executable as a fallback throughout.
- **Phase 4:** integrate the media engine and validate playback/download
  lifecycle parity on real Windows hardware.
- **Phase 5:** run regression, accessibility, performance and installer tests;
  only then propose switching the default EXE.

## Windows backdrop notes

The DWM system backdrop attribute is supported from Windows 11 build 22621.
The adapter requests `DWMSBT_MAINWINDOW` (Mica). If the OS rejects it, the
preview continues with its own rendered scene. This does not attempt to fake
native Windows blur on unsupported systems.

## Licensing

`rust-glass` is MIT OR Apache-2.0. Keep upstream notices and include the
applicable license texts in distributable packages when the dependency is
shipped. Do not copy upstream source into this repository.
