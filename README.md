<div align="center">

  <img src="./assets/brand/navplay_mark_1024.png" alt="NavPlay" width="144" />

  <h1>NavPlay</h1>

  <p>
    A premium, customizable entertainment hub powered by a flexible addon ecosystem.
    <br />
    Designed with iOS &amp; visionOS-inspired Liquid Glass surfaces, AMOLED Black contrast, and deep visual customization while preserving full multi-engine playback and addon compatibility.
  </p>

</div>

## Overview

**NavPlay** is a Kotlin Multiplatform &amp; Compose Multiplatform streaming and media hub, featuring:

- **Original NavPlay Brand Identity &amp; Liquid Glass Design System** (`GlassSurface`, `GlassCard`, `GlassButton`, `GlassSlider`, `GlassNavigationBar`, `GlassPlayerControls`, and real backdrop blur via Haze with automatic low-transparency fallbacks).
- **Four-Theme OTT UI System**: Switch seamlessly between **NavPlay**, **Netflix**, **Prime Video**, and **Disney+ Hotstar** experiences.
- **Appearance Studio &amp; Customization (Developer)** in Settings: AMOLED Black / Dark / Light / System themes, 8+ curated accent palettes + custom HSV/Hex mixer, Liquid Glass blur/opacity/border/radius controls, Motion &amp; Haptic tuning, Navigation Bar &amp; tab visibility controls, UI density scaling, Poster size/ratio/density/layout toggles, Typography controls, Player overlay customization, and JSON theme export/import.
- **Full Core Feature Set**: Stremio-compatible addons, QuickJS/WASM plugins, Media3/ExoPlayer + MPVKit + libass subtitles, Usenet/P2P/Debrid/Trakt/Simkl/MDBList/Plex/Jellyfin/Emby integrations, Downloads manager, Profiles, Watch Party, and 30+ localizations.

## Build from source

Configure `local.properties` with your `sdk.dir` (and optional `TMDB_API_KEY`, Supabase, and release signing properties).

### Android

Requires Android Studio / Android SDK:

```bash
# Universal Release APK
./gradlew :androidApp:assembleFullRelease

# Debug APK
./gradlew :androidApp:assembleFullDebug
```

### iOS

Requires macOS and Xcode:

```bash
env NUVIO_IOS_DISTRIBUTION=full xcodebuild \
  -project iosApp/iosApp.xcodeproj \
  -scheme iosApp \
  -configuration Debug \
  -sdk iphonesimulator \
  -derivedDataPath build/ios-derived-full-simulator \
  CODE_SIGNING_ALLOWED=NO \
  build
```

## License

Licensed under the [GNU General Public License v3.0](./LICENSE).
