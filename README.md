<a id="english"></a>
<h1 align="center">
  <img src="ic_launcher-web.png" width="88" height="88" alt="ZhihuPaper icon featuring a Hongshan jade dragon"><br>
  ZhihuPaper
</h1>

<p align="center"><strong>A lightweight Android reader for Zhihu Daily, with no account or ads</strong></p>

<p align="center">
  <a href="README.zh-CN.md">Chinese</a> · <strong>English</strong>
</p>

<p align="center">
  <a href="#screenshots">Screenshots</a> · <a href="#quick-start">Quick start</a> · <a href="#testing-and-contributing">Testing and contributing</a> · <a href="PRIVACY.md">Privacy</a>
</p>

## Screenshots

| Home | Article |
| :---: | :---: |
| <img src="screenshot/home.webp" width="220" alt="Featured story and the daily news feed"> | <img src="screenshot/article.webp" width="220" alt="Article text and the reading toolbar"> |
| **My Favorites** | **Settings** |
| <img src="screenshot/favorites.webp" width="220" alt="Saved articles and filter tabs in My Favorites"> | <img src="screenshot/settings.webp" width="220" alt="Large text, night mode, and image-loading settings"> |

## Features

| Area | What the app supports |
| --- | --- |
| Daily editions | Browse the latest edition and load earlier editions by date. Open the article outline, resume at the last reading position, or move to an adjacent story. |
| My Favorites | Star or unstar an article. Search local records or filter them by Favorites, Read Later, or All. |
| Offline reading | WorkManager schedules offline sync. When the network is unavailable, the reader falls back to content already cached on the device. |
| Reading preferences | Enlarge article text, enable night mode, or load images only on Wi-Fi. Preview, zoom, and save article images. |
| Sharing and links | Share story titles and links through Android, including to Evernote when installed. The app can open story deep links. |

Favorites and reading state stay on the device, and Android automatic backup is disabled. The local database retains existing read-later items, tags, notes, and highlights. The current interface has no controls for adding read-later items or editing tags, notes, or highlights. There is no import, export, or cloud sync. Uninstalling the app removes local records.

## Quick start

Install **JDK 21**, **Android SDK Platform 36**, **Build-Tools 35.0.0**, and **Platform-Tools**. Set `ANDROID_HOME` or add `sdk.dir` to the repository's ignored `local.properties` file. Use the included Gradle Wrapper; on Windows, use `gradlew.bat`.

From the repository root, build a Debug APK and install it on a connected device or emulator:

```bash
./gradlew --no-daemon :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

If multiple devices are connected, run `adb devices` and pass `-s` with the selected serial before `install`. Debug builds do not require a release signing key.

## Testing and contributing

| Goal | Entry point |
| --- | --- |
| Check the Debug build, JVM tests, and lint | `./scripts/verify-ci.sh` |
| Run device tests on Android 14 | [GitHub Actions emulator checks](https://github.com/cundong/ZhihuPaper/actions/workflows/android-emulator.yml). Run `feed` for homepage checks or `all` for the full device suite. |
| Verify a signed release | Configure signing and run `./scripts/verify-release.sh` to check APK contents, size, and signature. |

Standard CI compiles the device-test APK without launching an emulator. See the [contributing guide](CONTRIBUTING.md) and [project instructions](AGENTS.md) for the checks to run before submitting a change.

<details>
<summary><strong>Configure release signing</strong></summary>

Create a Java properties file outside the repository with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`. Set `ZHIHUPAPER_KEYSTORE_PROPERTIES` to its path. If unset, the build checks the ignored root `keystore.properties` file, then `.config/zhihupaper/signing/keystore.properties` under the user's home directory. Relative `storeFile` paths resolve against the properties file's directory. Never commit keys, passwords, or signing configuration.

```bash
./gradlew --no-daemon clean :app:assembleRelease
```

The APK is written to `app/build/outputs/apk/release/app-release.apk`. The release check also enforces a 2.75 MiB size limit.

</details>

## Technical overview

| Area | Current configuration |
| --- | --- |
| Build | JDK 21, Java 8 source and bytecode, Gradle 8.11.1, Android Gradle Plugin 8.10.1 |
| Android | Minimum API 21, compile and target API 36 |
| UI | AndroidX and Material Components; `:photoview` is the bundled image-zoom module |
| Networking and parsing | OkHttp 4.12.0, Gson 2.13.2, Jsoup 1.21.2 |
| Images, background work, and storage | Glide 4.16.0, WorkManager 2.10.0, SQLite (schema version 9) |

The `:app` module contains the app and its tests. Articles render in a restricted WebView using a local HTML template. The app disables cleartext network traffic. Release builds enable R8 and resource shrinking.

## Scope and license

- **Language:** The app UI is currently available in Chinese only. This switch changes the project documentation, not the app language.
- **Content:** The app gets its feed and articles from the upstream Zhihu Daily API. This project does not control the service or its content. If the service is unavailable, only previously cached content remains accessible.
- **Affiliation:** ZhihuPaper is an independent open-source project. It is not an official Zhihu client and is not affiliated with Zhihu.

Supported forms are `http(s)://daily.zhihu.com/story/…` and `zhihudaily://story/…`. These are regular deep links, not Android Verified App Links.

Source code is licensed under the [Apache License 2.0](LICENSE). The upstream API, articles, images, and related trademarks are outside that license. See the [privacy notice](PRIVACY.md) and [third-party notices](THIRD_PARTY_NOTICES.md).
