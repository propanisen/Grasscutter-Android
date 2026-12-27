# Grasscutter Android 7.3.0

Play on your own Grasscutter 7.3.0 server with the official Android app of the
anime game with the emergency food (7.3.0).
The phone needs no root.

![The launcher window before the game starts](docs/launcher.png)

The app is called **Grasscutter 7.3.0** and has its own app ID, so it is a separate app from the
official game.

Before the game starts, a window asks for your server and checks that it is online. The game waits
until you tap **Start game**. All proxy settings are there too, already set to the recommended
values (★). The window speaks 15 languages.

## How it fits together

| Part | Who needs it | What it does | How |
| --- | --- | --- | --- |
| **The app** | Every player | The official game with our launcher module and AnimeGamesProxy built in | `java Build.java install`, see [Build the app](#build-the-app) |
| **The server** | The server owner | [propanisen/Grasscutter](https://github.com/propanisen/Grasscutter) 7.3.0. It already has the Android region file (`OSRELAndroid7.3.0.json`). | See its README |
| **The download mirror** | The server owner (optional, recommended) | Your server hands out the game's 81 GB download itself, at LAN speed | `python3 server-mirror/mirror.py`, see [The download mirror](#the-download-mirror) |

Playing on someone else's server? Then you only need the app.

## Game versions and how long this works

This app follows the server: game version **7.3.0** for now. Not every new game version is
followed, only every second or third, so 7.4.0 will not come right after its release.

After the first login the game downloads about 81 GB. That works in one of these cases:

- **The official 7.3.0 servers are still online.** Graphics, audio and videos can then come from
  them, for the game and for `mirror.py`. For the game data `mirror.py`
  knows no download address, so a server mirror with at least that part is recommended. Once the
  official servers move on to a newer version, this way ends.
- **Your server has a full mirror.** Then the download comes from your server and keeps working
  after the official servers moved on.
- **A phone still has the 7.3.0 game and its data,** not updated. `mirror.py` copies everything it
  has from such a device, so the mirror can be filled from it even later.

Only the game data (about 1.3 GB) can never be downloaded. `mirror.py` copies it from the Windows
game 7.3.0 (not tested on a phone yet) or from a device.

> [!IMPORTANT]
> **Back up the 7.3.0 XAPK and the game data on your phone.** The official store only offers the
> newest version, and a newer game cannot connect to the server. Keep the XAPK, and keep the app
> installed (do not let it update) or copy its game data. Server owners: fill the mirror while
> 7.3.0 is still online.

## The download mirror

For server owners. The mirror is a folder on your server (e.g. `/opt/gc-mirror`) with all the files
the game downloads. `mirror.py` fills it with one command, on Linux, Windows or macOS with
Python 3:

```sh
cd server-mirror
python3 mirror.py
```

It needs the folder of the Windows game 7.3.0, or an Android device with the **official** 7.3.0
game (a phone over USB, or Waydroid; both need adb). It
guides you through everything: it asks for the game, asks for the voice languages, copies what the
game already has, downloads the rest from the official server, checks every file against the
official md5 and writes the region file for the server. Stopping and running it again goes on
where it stopped.

Then copy the mirror to the server and set `server.http.mirrorPath` in Grasscutter's
`config.json`. [server-mirror/README.md](server-mirror/README.md) explains every step, the options,
and how to copy and check the mirror.

## Build the app

### What you need

- **The official game as an XAPK** (742 MB):
  [the anime game 7.3.0 on APKPure](https://apkpure.com/genshin-impact-game/com.miHoYo.GenshinImpact/download/7.3.0_49735282_49816948).
- **Java 17 or newer** on your PC, e.g. [Eclipse Temurin](https://adoptium.net). Nothing else is
  needed to build.
- **adb** to install the app from your PC: the
  [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools)
  (Windows, Linux, macOS).

<details>
<summary>What is an XAPK?</summary>

An XAPK is a zip file with several APKs inside. The anime game comes as three:

- `com.miHoYo.GenshinImpact.apk`: the app itself
- `AssetBundles.apk`: game data that comes with the app
- `config.arm64_v8a.apk`: the program code for 64-bit ARM phones

All three must be installed together. That is why the install step below uses
`adb install-multiple` instead of `adb install`. The build unpacks the XAPK by itself.

</details>

### Step 1: Download this repository

Click **Code → Download ZIP** on GitHub and unpack it, or:

```sh
git clone https://github.com/propanisen/Grasscutter-Android.git
```

### Step 2: Put the XAPK into the `apk/src` folder

Copy the downloaded `.xapk` file into the folder `apk/src` of the repository (make the folder if
it is not there). Keep its name, and keep only one XAPK there.

### Step 3: Build and install

One command, the same on Windows, Linux and macOS. Open a terminal in the repository folder
(Windows: in the Explorer, type `cmd` into the address bar of the folder and press Enter) and run:

```sh
java Build.java
```

The build:
1. checks the XAPK and unpacks it to `apk/build/` (again whenever you put in another XAPK)
2. downloads AnimeGamesProxy 4.6 from its GitHub page and checks that it is the tested file
3. makes your own signing key in `keystore/` (only the first time)
4. builds our launcher module and AnimeGamesProxy into the game with LSPatch
5. gives all three APKs the app ID `org.grasscutter.game_730` and signs them with your key

At the end the three APKs are in the `apk` folder. It takes about a minute.

**Keep the `keystore` folder.** An update signed with another key cannot be installed over the app,
and you would have to uninstall it and download the game data again.

To install on the phone:

1. Turn on **USB debugging** on the phone: *Settings → About phone →* tap *Build number* seven
   times, then *Settings → Developer options → USB debugging*.
2. Connect the phone by USB and allow the PC when the phone asks.
3. Run:

   ```sh
   java Build.java install
   ```

   This builds again and installs all three APKs with `adb`. Without `adb` in the PATH,
   install the three APKs from `apk` with `adb install-multiple -r` yourself.
4. Some phones ask on their screen whether to allow the installation. Confirm it there.

**Coming from the 7.2.0 app?** The 7.3.0 app has its own app ID (`org.grasscutter.game_730`), so
it is installed next to the 7.2.0 app and downloads its game data again (about 81 GB). Keep the
7.2.0 app as long as you want to play on a 7.2.0 server.

**Coming from a build before 2026-12-14?** That one used the official app ID. The new app is
installed as a separate app and downloads the game data again (about 81 GB). Once it works, you
can uninstall the old one.

### Step 4: First start

1. Open **Grasscutter 7.3.0**. Our window appears, and the game waits behind it.
2. Enter your server's address (e.g. `192.168.1.30`) and its HTTP port (default `8088`). Tick
   **HTTPS** only if your server uses it.
3. Leave the proxy settings as they are. The recommended ones (★) are already on.
4. Tap **Start game**. The window checks the server and shows its version and the number of
   players online.
   - If the server does not answer, the window stays open with the error.
   - On the first start the game restarts once by itself to load the new settings.
5. The game downloads its data (from the mirror, if the server has one), then shows the login.
   Sign in with your Grasscutter account.

**No account yet?** Tap **Register now** in the login window. It opens the server's account page
in the game, where you create an account. **Forgot password** opens the same page to change the
password. No server console needed. The page also works in any browser at
`http://<server>:8088/account`. It is in the same 15 languages as the launcher window and follows
the phone's language. A forgotten password can only be reset by the server owner. On PC,
[GCLauncher](https://github.com/propanisen/GCLauncher) 0.5.1 or newer opens the same page from
the login window.

At the next start the window remembers your server. Tap **Start game** to go on.

## Status

Tested on an Android phone with 7.3.0 on 2026-12-17 (before that with 7.2.0).

| Part | State |
| --- | --- |
| Launcher window before the game, server check | ✅ |
| The game starts only after Start game is tapped | ✅ |
| Own name and app ID | ✅ Installing, downloading, signing in and playing work, also with 7.3.0. |
| Proxy settings in the window, saved for the next start | ✅ |
| Window languages | ✅ German, English and French tested; the other 13 are translated but not checked on a phone. |
| The game restarts by itself after the settings changed | ✅ |
| Login with a Grasscutter account | ✅ The server checks the password: a wrong one is turned down with "Invalid password" (tested 2026-12-20). |
| Register now / Forgot password in the login window open the server's account page | ✅ Creating an account there was not tried yet. |
| Game download from the server's mirror | ✅ Runs at LAN speed. |
| Filling the mirror with `mirror.py` | ✅ With Waydroid; with a phone not tested yet. |
| Playing | ✅ |
| Building with `java Build.java` on Linux | ✅ |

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
- **Password check.** The game encrypts the login password with the official account key, which
  only the official servers can read. The module swaps that key for the public half of the
  server's SDK key (`keys/private_key.der` in Grasscutter) when the game builds it, so the server
  can check the password (`PasswordKey.java`, hook on the `X509EncodedKeySpec` constructor).
- **Settings.** AnimeGamesProxy keeps its settings in the game's `ModuleConfig` preferences. The
  window reads them, shows them and writes them back when you tap Start game. The server address,
  the port and the language are kept in the module's own preferences.
- **New install.** The proxy settings start at the recommended values. The server address and
  port start empty.
- **Restart.** If a setting changed, the module starts the game again and skips its window once,
  because AnimeGamesProxy reads its settings only at start.
- **AnimeGamesProxy's start box.** AnimeGamesProxy shows a small "Settings" box at every start.
  The module hides it, because all of its settings are in our window.
  AnimeGamesProxy removes the box itself about 30 seconds later; if our window closed before
  that and took the box with it, the module skips that removal, which would otherwise crash the
  game (`AgpWindow.java`).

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
| `apk/` | The three built APKs. Not in the repository, like everything below it. |
| `apk/src/` | Put the XAPK here. AnimeGamesProxy is downloaded here. |
| `apk/build/` | Temporary files of the build. They can be deleted. |
| `module/` | Our launcher module: source, checks, and the built `grasscutter-launcher.apk`. |
| `third_party/lspatch/` | LSPatch 1.2, unchanged, with its license. |
| `third_party/apksig/` | apksig 8.13.2 from Google, unchanged, with its license. It signs the APKs. |
| `docs/` | The screenshot. |
| `keystore/` | Your signing key, made by the first build. Not in the repository. |
| `server-mirror/` | The download mirror for Android clients and `mirror.py`, which fills it. Only the README, `mirror.py` and `versions/` are in the repository. |

## Credits and licenses

| Project | Used for | License | Source |
| --- | --- | --- | --- |
| [Grasscutter](https://github.com/Grasscutters/Grasscutter) | The server | AGPL-3.0 | [github.com/Grasscutters/Grasscutter](https://github.com/Grasscutters/Grasscutter) |
| [LSPatch](https://github.com/JingMatrix/LSPatch) by JingMatrix and the LSPosed team | Builds the modules into the game without root. Included in `third_party/lspatch/`, unchanged. | GPL-3.0, see [third_party/lspatch/LICENSE](third_party/lspatch/LICENSE) | [release canary-492](https://github.com/JingMatrix/LSPatch/releases/tag/canary-492), commit `4d573639e4192c33afb3f1b76b16fc248dbeb830` |
| [apksig](https://android.googlesource.com/platform/tools/apksig/) by Google | Signs the APKs. Included in `third_party/apksig/`, unchanged. | Apache-2.0, see [third_party/apksig/LICENSE](third_party/apksig/LICENSE) | [android.googlesource.com/platform/tools/apksig](https://android.googlesource.com/platform/tools/apksig/), from [Google's Maven repository](https://dl.google.com/android/maven2/com/android/tools/build/apksig/8.13.2/) |
| [AnimeGamesProxy](https://github.com/Xuoos/AnimeGamesProxy) by Xuoos | Sends the game to your server. **Not included:** it has no license, so the build downloads it from its own release page. | none published | only builds are published |

Unofficial fan project, not affiliated with HoYoverse. Never use the login of your official account
on a private server. This repository contains no game files.
