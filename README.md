# Grasscutter Android 7.2.0

Play on a Grasscutter 7.2.0 server with the official Genshin Impact 7.2.0 app for Android.

The build takes the official APK and builds two modules into it with
[LSPatch](https://github.com/JingMatrix/LSPatch). The phone needs no root.

- **AnimeGamesProxy** sends the game to your server.
- **Our launcher module** shows a window before the game starts:
  - server address and port, with an online check
  - every AnimeGamesProxy setting
  - 15 languages

This repository holds only our own code and the guide. It contains no APK and no game files: download the official APK yourself and build from it.

**Status** (tested 2026-12-09 on an Android phone):

| Part | State |
| --- | --- |
| Launcher window before the game, server check | ✅ |
| AnimeGamesProxy settings in the window, saved for the next start | ✅ |
| Window languages | ✅ German and French tested; the other 13 are translated but not checked on the phone. |
| Game restarts by itself after the settings changed | ✅ |
| Login with a Grasscutter account | ✅ ⚠️ The server cannot check the password of Android logins yet: anyone who knows an account name can sign in with it. |
| Game download from the server's mirror | ✅ Runs at LAN speed. |
| Playing | ✅ |

## What you need

| What | Where from |
| --- | --- |
| Official Genshin Impact 7.2.0 (XAPK, 727 MB) | [APKPure, version 7.2.0](https://apkpure.com/genshin-impact-game/com.miHoYo.GenshinImpact/download/7.2.0_48751704_49008628). Put the `.xapk` file into `apk/`. |
| AnimeGamesProxy 4.6 and LSPatch 1.2 | Nothing to do: `build.sh` downloads them from their GitHub releases ([Xuoos/AnimeGamesProxy](https://github.com/Xuoos/AnimeGamesProxy/releases), [JingMatrix/LSPatch](https://github.com/JingMatrix/LSPatch/releases)) and checks that they are the tested files. |
| A Grasscutter 7.2.0 server with Android support | [propanisen/Grasscutter](https://github.com/propanisen/Grasscutter). The Android region file (`OSRELAndroid7.2.0.json`) is already part of it. |
| The download mirror on the server | Optional. Without it the phone downloads the 78 GB from the official server. See [tools/android-mirror-7.2.0](https://github.com/propanisen/Grasscutter/tree/main/tools/android-mirror-7.2.0). |
| JDK 17+, Android `build-tools` and a `platforms;android-*`, `zip`, `unzip`, `curl`, `adb` | See [Building](#building). |

### What is an XAPK?

An XAPK is a zip file with several APKs inside. The game is split into three:

- `com.miHoYo.GenshinImpact.apk`, the app itself
- `AssetBundles.apk`, the game data that comes with the app
- `config.arm64_v8a.apk`, the native libraries for 64-bit ARM phones

All three must be installed together, so a single `adb install` is not enough. Use `adb install-multiple`, as shown below. `build.sh` unpacks the XAPK by itself.

Check your download:

```sh
sha256sum "apk/Genshin+Impact_7.2.0_48751704_49008628_APKPure.xapk"
# c726da0ea269508e74f5a8d365533368c22e732d811f158561a090db9b8f3b0e  (727 151 703 bytes)
```

## Building

You need:
- a JDK (17 or newer)
- the Android command-line tools with `build-tools` and a platform:

  ```sh
  sdkmanager "build-tools;36.0.0" "platforms;android-35"
  ```

  Set `ANDROID_HOME` if the SDK is not in the default place.
- `zip`, `unzip` and `curl`

Then:

```sh
./build.sh
```

What the build does:
1. Unpacks the XAPK to `apk/xapk/` and downloads AnimeGamesProxy and LSPatch into `apk/`, if
   that is not done yet.
2. Compiles the launcher module and runs its checks.
3. Builds the module APK and signs it.
4. Runs LSPatch on the base APK with both modules embedded.
5. Signs the two other APKs with the same key and puts all three into `out/`.

The first build makes a new signing key in `keystore/`. **Keep it:** an update signed with another key cannot be installed over the app.

## Installing

Uninstall an official Genshin Impact first: the signature differs. Then:

```sh
adb install-multiple -r out/*.apk
```

## First start

1. Start the game. Our window appears.
2. Enter the server address (e.g. `192.168.178.30`) and the HTTP port (default `8088`). Tick HTTPS only if your server uses it.
3. The AnimeGamesProxy settings are already set to the recommended values, marked with ★. Leave them unless you know why to change them.
4. Tap **Start game**. The window checks the server and shows the version and the number of players online.
   - If the server does not answer, the window stays open with the error.
   - If the settings changed, the game restarts once by itself, because AnimeGamesProxy reads them only at start.
5. The game downloads its data from the server's mirror, then shows the login. Sign in with your Grasscutter account.
   No account yet? Open `http://<server>:8088/account` in a browser to create one or to change its password. No server console needed.

Your entries are saved and filled in at the next start.

## Contents

| Path | What it is |
| --- | --- |
| `apk/` | Put the XAPK here. AnimeGamesProxy and LSPatch are downloaded here. Not in the repository. |
| `module/src/org/grasscutter/launcher/` | The launcher module. |
| `module/test/` | Checks for the texts and the settings. `build.sh` runs them. |
| `module/stubs/` | The two Xposed API types the module compiles against. LSPatch brings the real ones. |
| `build.sh` | Builds the APKs. |
| `keystore/` | Signing key, made by the first build. Not in the repository. |
| `server-mirror/` | Place for a local copy of the server's download mirror (about 78 GB). Only its `README.md` is in the repository. |
| `out/` | The built APKs. Not in the repository. |
| `work/` | Temporary files. They can be deleted. |

## How the launcher module works

The module is a normal Xposed module that LSPatch embeds next to AnimeGamesProxy.

- **When the game starts**, it waits for the first screen and shows its window over it.
- **Settings.** AnimeGamesProxy keeps its settings in the game's `ModuleConfig` preferences. The window reads them, shows them and writes them back when you tap Start game. The server, the address and port, and the language are kept in the module's own preferences.
- **Recommended values.** On a new install all AnimeGamesProxy settings are set to the recommended values. Only the server address and port stay empty.
- **Restart.** If a setting changed, the module starts the game again and skips its window once.
- **AnimeGamesProxy's own start box.** AnimeGamesProxy shows a small "Settings" box at every start. The module hides it, because all of its settings are in our window.

## What the server needs

- The Grasscutter fork with the Android 7.2.0 region file (`data/version/7.2.0/OSRELAndroid7.2.0.json`).
- `server.http.mirrorPath` set to the mirror folder, e.g. `/opt/gc-mirror`.
- The mirror filled as described in `tools/android-mirror-7.2.0/README.md` of the Grasscutter repository.

## Credits

- [Grasscutter](https://github.com/Grasscutters/Grasscutter): the server.
- [Xuoos/AnimeGamesProxy](https://github.com/Xuoos/AnimeGamesProxy): sends the game to the server. Not part of this repository.
- [LSPatch](https://github.com/JingMatrix/LSPatch): builds the modules into the APK. Not part of this repository.
