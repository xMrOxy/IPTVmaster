![IPTVmaster Banner](docs/assets/banner.jpg)

# IPTVmaster

Adaptive single-APK IPTV player for **Android Mobile, Tablet, Android TV, Google TV, and Fire TV**, supporting **Xtream Codes API**, **M3U/M3U8 playlists**, and **XMLTV EPG**.

**Why IPTVmaster?** IPTVmaster was born to fight back against all those IPTV apps on device app stores that are bloated with ads, trackers, or paywalls — offering a **100% free, open-source, and ad-free** alternative.

## Privacy & Local-First

- **Zero External Servers:** IPTVmaster has **no backend server**, no analytics, no telemetry, and no tracking.
- **100% Local Credentials:** Your Xtream Codes credentials and M3U/XMLTV URLs are stored **exclusively locally** on your device.
- **Direct Connections Only:** The app connects directly to the IPTV server/playlist you configure. Additionally, it queries:
  - **TMDB API** when opening movie details (to enrich missing metadata, cast, and trailers when configured with a TMDB key);
  - **GitHub Releases** only when you manually check for updates or enable the opt-in startup update check (disabled by default);
  - **Cinemeta / OpenSubtitles** only when you manually search for online subtitles in the player;
  - **Public Speedtest endpoints** only when you manually run the built-in Speedtest.

> **Disclaimer:** IPTVmaster is strictly a media player application. It does **not** provide, host, or include any IPTV channels, playlists, or media content. Users must supply their own legal playlists or Xtream credentials.

> **Language Notice:** IPTVmaster supports **English** and **Italian** (follows system language by default, switchable in Settings).

## Platform Support

| Platform | Status | Minimum Version / Notes |
| :--- | :--- | :--- |
| **Android (Mobile & Tablet)** | ✅ Supported (`v1.x.x`) | Android 7.0+ (`minSdk 24`) |
| **Android TV / Google TV / Fire TV** | ✅ Supported (`v1.x.x`) | Android 7.0+ (`minSdk 24`), full D-pad support |
| **Windows** | 🚧 Planned (`v2.x.x`) | After `v1` is rock-solid on Android & TV |
| **Linux** | 🚧 Planned (`v2.x.x`) | After `v1` is rock-solid on Android & TV |
| **macOS** | 🗓️ Planned (`v3.x.x`) | Future desktop expansion |

## Screenshots

| Home | Live TV & EPG |
| :---: | :---: |
| ![Home](docs/assets/screenshots/main_page.png) | ![Live TV](docs/assets/screenshots/LiveTv_example_page.png) |

| Speedtest (Live) | Speedtest (Results) |
| :---: | :---: |
| ![Speedtest Running](docs/assets/screenshots/speedtest_page.png) | ![Speedtest Completed](docs/assets/screenshots/completed_speedtest.png) |

| Profile / Login | Profile Manager |
| :---: | :---: |
| ![Profile Setup](docs/assets/screenshots/initial_page.png) | ![Profile Manager](docs/assets/screenshots/profile_manager.png) |

## Features

- **Adaptive UI (Mobile + TV):** Single APK supporting touchscreens and D-pad / remote control navigation (`LEANBACK_LAUNCHER` + `LAUNCHER`).
- **Playlist & API Support:** Xtream Codes (`player_api.php`, `xmltv.php`, `get.php`), M3U/M3U8 parsing, and gzipped XMLTV EPG.
- **Media3 (ExoPlayer) Playback:** HLS/DASH/TS support, Picture-in-Picture (PiP) with Play/Pause controls, audio track/boost selection, and "Back to Live" support.
- **Built-in Speedtest:** Multi-stream download/upload speedtest with ping, jitter, and packet loss metrics.
- **Offline-first Catalog:** Room database + Paging 3 for large Live TV, VOD, and Series catalogs, plus favorites and watch history.

## Tech Stack

- **Language & UI:** Kotlin 2.0, Jetpack Compose, Material 3, TV Material (`androidx.tv:tv-material`)
- **Architecture:** Clean Architecture (Domain / Data / UI), Hilt DI, Coroutines & Flow
- **Storage:** Room, Paging 3, DataStore Preferences
- **Networking & Media:** Retrofit, OkHttp, Kotlinx Serialization, Coil 3, AndroidX Media3 (ExoPlayer)

## Requirements

- **JDK 17**
- **Android SDK** (compileSdk 34, minSdk 24, targetSdk 34)

## Download & Install

<img src="docs/assets/logos/downloader_logo.png" width="200" alt="Downloader" />

- **APK Download:** Grab the latest release from [GitHub Releases](https://github.com/xMrOxy/IPTVmaster/releases).
- **Android TV / Fire TV (Downloader app):** Open the **Downloader** app and enter code **`9320650`** to download and install IPTVmaster directly on your TV.

## Getting Started

1. Clone the repository:
   ```bash
   git clone https://github.com/xMrOxy/IPTVmaster.git
   cd IPTVmaster
   ```
2. Ensure `ANDROID_HOME` (or `local.properties` with `sdk.dir=...`) and `JAVA_HOME` (JDK 17) are configured.
3. Build the debug APK:
   ```bash
   ./gradlew assembleDebug --no-daemon
   ```
4. Run unit and Robolectric JVM tests:
   ```bash
   ./gradlew testDebugUnitTest --no-daemon
   ```

## Release Signing (Optional)

Release signing is configured via environment variables or a local (gitignored) `keystore.properties` file in the project root:

```properties
storeFile=iptvmaster-release.jks
storePassword=your_store_password
keyAlias=your_key_alias
keyPassword=your_key_password
```

Alternatively, set `IPTVMASTER_STORE_FILE`, `IPTVMASTER_STORE_PASS`, `IPTVMASTER_KEY_ALIAS`, and `IPTVMASTER_KEY_PASS` in your environment.

## Contributing

Any kind of contribution is very welcome — even **micro UI/UX fixes**! IPTVmaster is built around simplicity, ease of use, and clarity, so UI/UX polish is fundamental to the project. Feel free to open an issue or submit a Pull Request.

## Roadmap & Versioning

### Versioning (`vMAJOR.MINOR.PATCH`)

IPTVmaster follows a semantic-style `vX.Y.Z` versioning scheme:
- **`MAJOR` (`X.0.0`):** Big updates and major platform milestones.
- **`MINOR` (`0.Y.0`):** Significant updates, such as new features.
- **`PATCH` (`0.0.Z`):** Bug fixes and minor improvements.

### Roadmap

- **v1.x.x (Current):** Full stability, polish, and multi-language support on **Android** (Mobile/Tablet) and **Android TV / Google TV / Fire TV**. We will only move to v2 once v1 is completely solid on these platforms.
- **v2.x.x:** Expansion to desktop platforms — **Windows** and **Linux**.
- **v3.x.x:** Expansion to **macOS** and further platforms.

## License

This project is licensed under the **GNU General Public License v3.0 (GPLv3)** — see [LICENSE](LICENSE) for details.
