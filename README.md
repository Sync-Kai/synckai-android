<p align="center"><img src="docs/images/kai-icon.svg" alt="" width="96"></p>

<h1 align="center">SyncKai for Android</h1>

<p align="center"><strong>Watch anime in the Crunchyroll, ADN, Netflix, Disney+ or Prime Video app. Your AniList and MyAnimeList lists update themselves.</strong></p>

<p align="center"><a href="https://synckai.app/en/">synckai.app</a> · <a href="https://github.com/Sync-Kai/SyncKai">Browser extension</a></p>

<p align="center">
  <a href="https://github.com/Sync-Kai/synckai-android/actions/workflows/ci.yml"><img alt="CI" src="https://github.com/Sync-Kai/synckai-android/actions/workflows/ci.yml/badge.svg?branch=develop"></a>
  <img alt="Android 10 or later" src="https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white">
  <a href="LICENSE"><img alt="License: MIT" src="https://img.shields.io/badge/license-MIT-blue.svg"></a>
</p>

<p align="center">
  <img src="docs/images/watching.png" alt="Watching: the series in progress and their next episode" width="150">
  <img src="docs/images/anime.png" alt="Anime page: figures, synopsis and where to watch" width="150">
  <img src="docs/images/schedule.png" alt="Schedule: the announced series and sequels" width="150">
  <img src="docs/images/search.png" alt="Search: an anime by title or by filters" width="150">
</p>

**SyncKai for Android** is the companion of the [SyncKai browser extension](https://github.com/Sync-Kai/SyncKai). Watch an episode in its official app as usual: SyncKai recognizes the series, finds the right entry and saves your progress to AniList and/or MyAnimeList once the episode is almost over (85% by default).

Example: you finish episode 14 of « Tokyo Revengers » season 2 on Disney+. AniList splits that season in two, so SyncKai saves episode 1 of the second entry.

> [!NOTE]
> The app is in development. It is not on Google Play: see [Install](#install).

## Features

- **Automatic sync** to AniList and MyAnimeList, together or separately. SyncKai never guesses: when in doubt it asks once and remembers your answer.
- **Watching**: your series in progress, the next episode, progress, status, score and comment.
- **Schedule**: the week's episodes and the announced sequels, with a notification when a new one comes out.
- **Home screen widget**: the next episode, what is left to catch up on or the whole week, depending on its size.
- **Activity**: what SyncKai saved, what is left to check, and AniList's feed with likes and comments.
- **Search** by title or filters, anime pages, characters, voices, staff, studios and members.
- **For you**: suggestions picked from the series you rated best, watch orders and similar series.
- **Profile**: your statistics, as detailed as AniList's.
- **Your data**: backup file, and a comparison of your two lists.
- Phones and tablets, nine languages: English, French, German, Spanish (Spain and Latin America), Italian, Brazilian Portuguese, Japanese and Polish.

## Permissions and privacy

SyncKai has no account and no server of its own. It asks for two Android permissions:

| Permission | What it is for |
| --- | --- |
| Notification access | Read which episode is playing, its position and its duration. |
| Accessibility service | Read the name of the series on screen, in the five streaming apps only. It never taps for you and never reads what you type. |

It also has network access, and knows whether the phone is online: an episode added offline waits for the network.

Your watch history stays on the phone. Titles are sent to AniList to find the right entry, and your progress goes to the accounts you connect. Their sign-in tokens are encrypted on the phone. The « Translate » button of a synopsis uses Google's ML Kit: the translation is done on the phone, but the library may send usage diagnostics to Google. Details: [privacy policy](PRIVACY.md).

## Known limits

- The streaming app must be in a language SyncKai can read: SyncKai's nine languages for Netflix, French and English for Prime Video and Crunchyroll, French for Disney+ and ADN. Details in the [roadmap](docs/roadmap.md#known-limits).
- Except on Disney+, the name of the series has to appear on screen once, on its page or in the player. Without it, the episode is not saved.

## Install

Android 10 or later.

Google Play Protect usually blocks an APK downloaded with the phone's browser: it [distrusts](https://developers.google.com/android/play-protect/warning-dev-guidance) any such app that reads the screen or the notifications. SyncKai does both to recognize the episode, and its [privacy policy](PRIVACY.md) says what becomes of it. Keep Play Protect on, and install SyncKai from a computer, with a USB cable:

1. On the phone, turn on [USB debugging](https://developer.android.com/studio/debug/dev-options), plug the cable in and accept the computer.
2. On the computer, run the commands below: they install Google's [platform tools](https://developer.android.com/tools/releases/platform-tools) (`adb`), download the latest SyncKai and install it on the phone.
3. Turn USB debugging off again: it lets a computer you accepted install apps and read files.
4. Open SyncKai and allow notification access and screen reading. If Android refuses, open the app info, then the ⋮ menu, and choose [« Allow restricted settings »](https://support.google.com/android/answer/12623953).

Windows, in PowerShell. Once `adb` is installed, open a new window for the rest:

```powershell
winget install --id Google.PlatformTools --exact
```

```powershell
$apk = (irm https://api.github.com/repos/Sync-Kai/synckai-android/releases/latest).assets | ? name -like '*.apk'
iwr $apk.browser_download_url -OutFile "$env:TEMP\SyncKai.apk" -UseBasicParsing
adb install -r "$env:TEMP\SyncKai.apk"
```

macOS or Linux, with `adb` from `brew install --cask android-platform-tools` or `sudo apt install adb`:

```sh
url=$(curl -fsSL https://api.github.com/repos/Sync-Kai/synckai-android/releases/latest | grep -o 'https://[^"]*\.apk')
curl -fL "$url" -o /tmp/SyncKai.apk
adb install -r /tmp/SyncKai.apk
```

`Success` means it is installed. `INSTALL_FAILED_VERIFICATION_FAILURE` means Play Protect refused it this way too, which can happen on some devices. With several devices plugged in, run `adb devices`, then add `-s` and the device's name after `adb`.

Only install an APK that comes from this repository. SyncKai then tells you when a new version is out, and installs it from the app.

To try the next version, each [CI run of `develop`](https://github.com/Sync-Kai/synckai-android/actions/workflows/ci.yml?query=branch%3Adevelop) keeps a test build, `synckai-debug-apk` (a GitHub account is needed to download it). It installs next to SyncKai, as « SyncKai Test » with a green icon; keep detection on in only one of the two.

## Development

The details of the detection, the matching and each screen are in [docs/how-it-works.md](docs/how-it-works.md), what comes next in [docs/roadmap.md](docs/roadmap.md).

### Modules

| Module | Role |
| --- | --- |
| `:core` | Pure Kotlin, no Android. `detection/` holds one detector per platform, `tracking/` decides when an episode is finished, `matching/` runs the engine that finds the AniList entry, `sync/` decides what is written to the list, `list/` holds the rules of « Mes séries », `profile/` those of the profile statistics. |
| `:app` | Services, storage (DataStore) and Compose screens. |

The screens read by the detectors were captured in French on a real phone (all platforms), in SyncKai's nine languages for Netflix, and in English on an emulator (Prime Video and Crunchyroll). Disney+ in English was never observed. Another language stays unknown until its screens are captured.

### Build

Requires JDK 17+ and the Android SDK (platform 37.1).

```sh
./gradlew :core:test                 # detection, tracking and matching
./gradlew :app:testDebugUnitTest     # screens and manifest
./gradlew :app:recordRoborazziDebug  # screenshots in app/build/outputs/roborazzi
./gradlew :app:lintDebug :app:assembleDebug
```

CI runs all of it on every push and keeps the debug APK as an artifact. A push to `main` also publishes the version ([docs/releasing.md](docs/releasing.md)).

### Signing

`app/debug.keystore` is a shared development key with the standard Android password, so that each debug build installs over the previous one. It protects nothing. The release key must never be committed.

## Credits

The look follows the extension's charter ([docs/design](https://github.com/Sync-Kai/SyncKai/tree/develop/docs/design)): same tokens, icons and row layout. Fonts: [Nunito](https://github.com/googlefonts/nunito) ([license](docs/NUNITO-LICENSE.txt)) and M PLUS Rounded 1c ([license](docs/MPLUS-ROUNDED-LICENSE.txt)), SIL Open Font License. SyncKai is not affiliated with the streaming platforms; their logos belong to them.

## License

[MIT](LICENSE)
