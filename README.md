# Grasscutter Android 7.2.0

Play on your own Grasscutter 7.2.0 server with the official Android app of the
anime game with the emergency food (7.2.0).
The phone needs no root.

![The launcher window before the game starts](docs/launcher.png)

The app is called **Grasscutter 7.2.0** and has its own app ID, so it is a separate app from the
official game.

Before the game starts, a window asks for your server and checks that it is online. The game waits
until you tap **Start game**. All proxy settings are there too, already set to the recommended
values (★). The window speaks 15 languages.

**Status** (tested on an Android phone, last on 2026-12-14):

| Part | State |
| --- | --- |
| Launcher window before the game, server check | ✅ |
| The game starts only after Start game is tapped | ✅ |
| Own name and app ID | ✅ Installing, downloading, signing in and playing work. |
| Installed next to the official game | ❔ Not tested yet. |
| Proxy settings in the window, saved for the next start | ✅ |
| Window languages | ✅ German, English and French tested; the other 13 are translated but not checked on a phone. |
| The game restarts by itself after the settings changed | ✅ |
| Login with a Grasscutter account | ✅ ⚠️ The server cannot check the password of Android logins yet: anyone who knows an account name can sign in with it. |
| Register now / Forgot password in the login window open the server's account page | ✅ Creating an account there was not tried yet. |
| Game download from the server's mirror | ✅ Runs at LAN speed. |
| Playing | ✅ |
| Building with `java Build.java` on Linux | ✅ |
| Building on Windows and macOS | ❔ Not tested yet. |

## What you need

- **The official game as an XAPK** (727 MB):
  [the anime game 7.2.0 on APKPure](https://apkpure.com/genshin-impact-game/com.miHoYo.GenshinImpact/download/7.2.0_48751704_49008628).
- **Java 17 or newer** on your PC, e.g. [Eclipse Temurin](https://adoptium.net). Nothing else is
  needed to build.
- **adb** to install the app from your PC: the
  [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools)
  (Windows, Linux, macOS).
- **A Grasscutter 7.2.0 server with Android support**:
  [propanisen/Grasscutter](https://github.com/propanisen/Grasscutter). Its download mirror is
  optional, see [Server](#server).

<details>
<summary>What is an XAPK?</summary>

An XAPK is a zip file with several APKs inside. The anime game comes as three:

- `com.miHoYo.GenshinImpact.apk`: the app itself
- `AssetBundles.apk`: game data that comes with the app
- `config.arm64_v8a.apk`: the program code for 64-bit ARM phones

All three must be installed together. That is why the install step below uses
`adb install-multiple` instead of `adb install`. The build unpacks the XAPK by itself.

</details>

## Step 1: Download this repository

Click **Code → Download ZIP** on GitHub and unpack it, or:

```sh
git clone https://github.com/propanisen/Grasscutter-Android.git
```

## Step 2: Put the XAPK into the `apk` folder

Copy the downloaded `.xapk` file into the `apk` folder of the repository. Keep its name.

## Step 3: Build and install

One command, the same on Windows, Linux and macOS. Open a terminal in the repository folder
(Windows: in the Explorer, type `cmd` into the address bar of the folder and press Enter) and run:

```sh
java Build.java
```

The build:
1. checks the XAPK and unpacks it to `apk/xapk/`
2. downloads AnimeGamesProxy 4.6 from its GitHub page and checks that it is the tested file
3. makes your own signing key in `keystore/` (only the first time)
4. builds our launcher module and AnimeGamesProxy into the game with LSPatch
5. gives all three APKs the app ID `org.grasscutter.game_720` and signs them with your key

At the end the three APKs are in the `out` folder. It takes about a minute.

**Keep the `keystore` folder.** An update signed with another key cannot be installed over the app,
and you would have to uninstall it and download the game data again.

### Install on the phone

1. Turn on **USB debugging** on the phone: *Settings → About phone →* tap *Build number* seven
   times, then *Settings → Developer options → USB debugging*.
2. Connect the phone by USB and allow the PC when the phone asks.
3. Run:

   ```sh
   java Build.java install
   ```

   This builds again and installs all three APKs with `adb`. Without `adb` in the PATH,
   install the three APKs from `out` with `adb install-multiple -r` yourself.
4. Some phones ask on their screen whether to allow the installation. Confirm it there.

**Coming from a build before 2026-12-14?** That one used the official app ID. The new app is
installed as a separate app and downloads the game data again (about 78 GB). Once it works, you
can uninstall the old one.

## Step 4: First start

1. Open **Grasscutter 7.2.0**. Our window appears, and the game waits behind it.
2. Enter your server's address (e.g. `192.168.1.30`) and its HTTP port (default `8088`). Tick
   **HTTPS** only if your server uses it.
3. Leave the proxy settings as they are. The recommended ones (★) are already on.
4. Tap **Start game**. The window checks the server and shows its version and the number of
   players online.
   - If the server does not answer, the window stays open with the error.
   - On the first start the game restarts once by itself to load the new settings.
5. The game downloads its data, then shows the login. Sign in with your Grasscutter account.

**No account yet?** Tap **Register now** in the login window. It opens the server's account page
in the game, where you create an account. **Forgot password** opens the same page to change the
password. No server console needed. The page also works in any browser at
`http://<server>:8088/account`. It is in the same 15 languages as the launcher window and follows
the phone's language. A forgotten password can only be reset by the server owner. On PC,
[GCLauncher](https://github.com/propanisen/GCLauncher) 0.5.1 or newer opens the same page from
the login window.

At the next start the window remembers your server. Tap **Start game** to go on.

## Server

The server needs [propanisen/Grasscutter](https://github.com/propanisen/Grasscutter) from
v7.2.0-23 on. It already contains the Android region file (`OSRELAndroid7.2.0.json`).

The game downloads about 78 GB after the first login. Without a mirror it comes from the official
server. With the mirror it comes from your own server, at LAN speed, and keeps working when the
official servers move on to a newer version. How to set it up on Linux or Windows:
[tools/android-mirror-7.2.0](https://github.com/propanisen/Grasscutter/tree/main/tools/android-mirror-7.2.0).
The folder [server-mirror](server-mirror/README.md) explains how to keep a copy of the mirror on
your PC.

## How the launcher module works

The module (`module/`) is an Xposed module. LSPatch builds it into the game next to
AnimeGamesProxy.

- **The game waits.** While the window is open, the module gives Android an empty screen instead
  of the game's first one. Start game opens the real one (`Gate.java`, hook on Android's
  `Instrumentation.newActivity`).
- **Login waits.** Should the game run already, the module holds back its login screen until you
  tap Start game (`LoginHold.java`, hook on `Instrumentation.execStartActivity`, for the account
  SDK's screens only).
- **Own app ID.** The build changes the ID only in the manifests. The game still looks up its
  texts and images under the official ID, so the module translates that lookup (`OwnId.java`, hook
  on `Resources.getIdentifier`).
- **Settings.** AnimeGamesProxy keeps its settings in the game's `ModuleConfig` preferences. The
  window reads them, shows them and writes them back when you tap Start game. The server address,
  the port and the language are kept in the module's own preferences.
- **New install.** The proxy settings start at the recommended values. The server address and
  port start empty.
- **Restart.** If a setting changed, the module starts the game again and skips its window once,
  because AnimeGamesProxy reads its settings only at start.
- **AnimeGamesProxy's start box.** AnimeGamesProxy shows a small "Settings" box at every start.
  The module hides it, because all of its settings are in our window.

### Changing the module

The repository holds the built module as `module/grasscutter-launcher.apk`, so players do not need
the Android SDK. After changing `module/src`, rebuild it with:

```sh
ANDROID_HOME=<path to the Android SDK> module/build-module.sh
```

It needs `build-tools` and a platform (`sdkmanager "build-tools;36.0.0" "platforms;android-35"`)
and runs the checks in `module/test` first.

## Contents

| Path | What it is |
| --- | --- |
| `Build.java` | The build, for every system: `java Build.java [install]`. |
| `apk/` | Put the XAPK here. AnimeGamesProxy is downloaded here. Not in the repository. |
| `module/` | Our launcher module: source, checks, and the built `grasscutter-launcher.apk`. |
| `third_party/lspatch/` | LSPatch 1.2, unchanged, with its license. |
| `third_party/apksig/` | apksig 8.13.2 from Google, unchanged, with its license. It signs the APKs. |
| `docs/` | The screenshot. |
| `keystore/` | Your signing key, made by the first build. Not in the repository. |
| `server-mirror/` | Place for a local copy of the server's download mirror. Only its `README.md` is in the repository. |
| `out/` | The built APKs. Not in the repository. |
| `work/` | Temporary files. They can be deleted. |

## Credits and licenses

| Project | Used for | License | Source |
| --- | --- | --- | --- |
| [Grasscutter](https://github.com/Grasscutters/Grasscutter) | The server | AGPL-3.0 | [github.com/Grasscutters/Grasscutter](https://github.com/Grasscutters/Grasscutter) |
| [LSPatch](https://github.com/JingMatrix/LSPatch) by JingMatrix and the LSPosed team | Builds the modules into the game without root. Included in `third_party/lspatch/`, unchanged. | GPL-3.0, see [third_party/lspatch/LICENSE](third_party/lspatch/LICENSE) | [release canary-492](https://github.com/JingMatrix/LSPatch/releases/tag/canary-492), commit `4d573639e4192c33afb3f1b76b16fc248dbeb830` |
| [apksig](https://android.googlesource.com/platform/tools/apksig/) by Google | Signs the APKs. Included in `third_party/apksig/`, unchanged. | Apache-2.0, see [third_party/apksig/LICENSE](third_party/apksig/LICENSE) | [android.googlesource.com/platform/tools/apksig](https://android.googlesource.com/platform/tools/apksig/), from [Google's Maven repository](https://dl.google.com/android/maven2/com/android/tools/build/apksig/8.13.2/) |
| [AnimeGamesProxy](https://github.com/Xuoos/AnimeGamesProxy) by Xuoos | Sends the game to your server. **Not included:** it has no license, so the build downloads it from its own release page. | none published | only builds are published |

Unofficial fan project, not affiliated with HoYoverse. Never use the login of your official account
on a private server. This repository contains no game files.
