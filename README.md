# IPTVmaster

Adaptive single-APK IPTV player for **Android Mobile, Tablet, Android TV, Google TV, and Fire TV**, supporting **Xtream Codes API**, **M3U/M3U8 playlists**, and **XMLTV EPG**.

> **Disclaimer:** IPTVmaster is strictly a media player application. It does **not** provide, host, or include any IPTV channels, playlists, or media content. Users must supply their own legal playlists or Xtream credentials.

> **Language Notice:** IPTVmaster is an Italian project — the app UI is currently in **Italian**. Multi-language support (English and more) is planned and coming soon.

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
4. Run unit tests + deterministic 4-tier E2E JVM suite:
   ```bash
   ./gradlew testDebugUnitTest -Pe2eTests=true --no-daemon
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

## License

This project is licensed under the **GNU General Public License v3.0 (GPLv3)** — see [LICENSE](LICENSE) for details.
