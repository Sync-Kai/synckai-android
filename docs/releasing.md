# Releases

SyncKai is distributed as an APK on the [releases page](https://github.com/Sync-Kai/synckai-android/releases). It left Google Play's internal testing on 2026-12-30.

A push to `main` whose tests, lint and APK pass publishes the version of `app/build.gradle.kts` (`v0.89.0` and `SyncKai-0.89.0.apk`). When that version is already published, nothing is sent. Installed copies find it by themselves (`service/AppUpdater.kt`).

## The key

The APK is signed with the key kept in two GitHub secrets, `RELEASE_KEYSTORE` (the file in base64) and `RELEASE_PASSWORD`. It was made with `keytool` on 2026-12-30 (PKCS12, alias `synckai`); it is not the former upload key of Google Play.

**Keep the file and its password in a password manager.** Android only installs an update signed with the same key. If the key is lost, everyone has to uninstall SyncKai and install it again. GitHub never shows a secret back.

A copy installed by Google Play is signed by Google: it has to be uninstalled before the APK can be installed.

## What Google asks outside Google Play

- [Developer verification](https://developer.android.com/developer-verification) reaches every region in 2027: `app.synckai.android` and the fingerprint of this key have to be registered in the Play Console before that.
- Play Protect [can block](https://developers.google.com/android/play-protect/warning-dev-guidance) an APK downloaded with a browser when it asks for accessibility or notification access, which SyncKai does. An appeal can be filed from that page.
