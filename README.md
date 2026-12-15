# SonicFlow

An Android music player built with Jetpack Compose and Material 3 Expressive: local library playback plus
YouTube Music streaming, a multi-provider synced-lyrics engine, and real-time audio processing.

> **Attribution.** SonicFlow is a derivative work based on
> [SpatialFlow](https://github.com/MythicalSHUB/SpatialFlow) by Shubham Karande, used under the
> Apache License 2.0. See [NOTICE](NOTICE) for the original attribution and the branding terms.

## What it does

- **Local playback** — library scanning, playlists, favorites, history, tag editing.
- **Streaming** — YouTube Music integration through InnerTube, with online search and discovery.
- **Lyrics** — synced/LRC and karaoke rendering with a multi-provider fallback engine
  (LRCLIB, SyncLRC, Paxsenix, YouTube Music, embedded tags) and a confidence-based provider router.
- **Audio processing** — equalizer, bass boost, loudness analysis and volume normalization.
- **Downloads** — offline saving of streamed tracks with a download manager and notifications.
- **Android integration** — three app widgets, media session with lock-screen controls, sleep timer,
  music haptics, backup and restore.

## Requirements

| Tool | Version |
| --- | --- |
| JDK | 21 |
| Android SDK | platform 37 (`compileSdk 37`), `minSdk 25` |
| Gradle | provisioned by the wrapper (`9.3.1`) |

The Android SDK location is read from `local.properties` (`sdk.dir=...`) or from `ANDROID_HOME`.

The build JVM is pinned by `gradle/gradle-daemon-jvm.properties` (`toolchainVersion=21`, vendor JetBrains)
and Gradle provisions that JDK itself, so locally only a working `java` launcher is needed. The bytecode
target stays at Java 17 (`compileOptions`), which is what Android supports with `minSdk 25`; CI sets up the
same JDK 21.

```properties
# local.properties (never committed)
sdk.dir=/path/to/Android/Sdk
```

## Build

```bash
git clone https://github.com/Alexbyxd/SonicFlow.git
cd SonicFlow
./gradlew assembleDebug        # app/build/outputs/apk/debug/
./gradlew test                 # unit tests
```

Release builds need signing material in `local.properties` (`KEYSTORE_FILE`, `KEYSTORE_PASSWORD`,
`KEY_ALIAS`, `KEY_PASSWORD`) or the matching `ANDROID_KEYSTORE_*` / `ANDROID_KEY_*` environment
variables.

## Project layout

```
app/src/main/java/com/alexbyxd/sonicflow/
├── data/        library, database, InnerTube (YouTube Music), lyrics engine
├── player/      playback, loudness analysis, volume normalization
├── service/     MediaSession playback service
├── ui/          Compose screens, widgets, theme
├── update/      GitHub release update checker
└── util/        downloads, cache, favorites, haptics
```

## Upstream relationship

`origin` is this fork. The original project is kept as a read-only remote for reference:

```bash
git remote add upstream https://github.com/MythicalSHUB/SpatialFlow.git
git fetch upstream
```

Upstream changes are not merged automatically: this project diverges in application id
(`com.alexbyxd.sonicflow`), branding and external integrations.

## License

Source code is licensed under the [Apache License 2.0](LICENSE).

The `SpatialFlow` name, logo, application icon and other branding of the original project are
**not** covered by that license and are not used here; SonicFlow ships its own icon and visual
identity. See [NOTICE](NOTICE).
