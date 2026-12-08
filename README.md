# Grasscutter Android 7.2.0

An Android client for a Grasscutter 7.2.0 server.

- At start it asks for the server address and port and checks that the server is online.
- Then it sends every HoYoverse address to that server, as the PC patch does: login, dispatch, telemetry, log upload and web pages.
- Downloads come from the server's `/mirror`.

This repository holds only our own code and the guide. It contains no APK and no game files: the APK is a modified copy of the game, so build it yourself from an APK you downloaded yourself.

**Status** (tested 2026-12-08 on an Android phone):

| Part | State |
| --- | --- |
| Server dialog at every start, server check | ✅ |
| All HoYoverse addresses go to the chosen server | ✅ |
| Login with a Grasscutter account | ✅ |
| Game download (≈ 54 GB with one voice language) from the server's mirror | ✅ Runs at LAN speed. |
| Playing | ❔ Not tested yet. |

## What you need

| What | Where from |
| --- | --- |
| `720GI_OS_Clone_V3.apk`, the YuukiPS 7.2 clone | Download it yourself from YuukiPS. Put it into `apk/`. |
| A Grasscutter 7.2.0 server with Android support | [propanisen/Grasscutter](https://github.com/propanisen/Grasscutter). The Android region file (`OSRELAndroid7.2.0.json`) is already part of it; you do not download it separately. |
| The download mirror on the server | Optional, but without it the phone downloads the 78 GB from the official server. See [tools/android-mirror-7.2.0](https://github.com/propanisen/Grasscutter/tree/main/tools/android-mirror-7.2.0). |
| JDK 17+, Android `build-tools` and `platforms;android-35`, `zip` | See [Building](#building). |

### Checking your copy of the clone

The build is tested with exactly this file. If you get the clone from somewhere other than
YuukiPS, compare it before building:

```sh
sha256sum apk/720GI_OS_Clone_V3.apk
# 7ab033a7cd7d84df7a6efa84c716f165f7aaf3d57af5d679f63a16fdbad00506  (736 595 553 bytes)
```

Keep your copy. If YuukiPS stops offering it, this build has no other input.

### Why not the official APK?

The official app cannot talk to a private server, even with all addresses redirected:

- It checks that every dispatch answer is signed with HoYoverse's key, and it encrypts the login
  for HoYoverse's key. A private server has neither key.
- Changing that means patching the protected game code, which the clone already does and this
  repository does not.

The PC client has the same limit; there it is solved by a client patch.

## Contents

| Path | What it is |
| --- | --- |
| `apk/` | Put `720GI_OS_Clone_V3.apk` here. Not in the repository. |
| `patch/src/com/yuuki/patch/` | Our patch code. It replaces the clone's `classes5.dex`. |
| `patch/test/UrlHookTest.java` | Checks the address rules. `build.sh` runs it. |
| `build.sh`, `tools/replace_entry.sh` | Build the APK. |
| `keystore/` | Signing key, made by the first build. Not in the repository. **Keep it:** an update signed with another key cannot be installed over the app. |
| `server-mirror/` | Place for a local copy of the server's download mirror (about 78 GB). Only its `README.md` is in the repository; it says what goes where on a new container. |
| `out/` | The built APK. Not in the repository. |
| `work/` | Temporary files. They can be deleted. |

## How it works

The clone APK by YuukiPS is the game with a few calls into its own classes `com.yuuki.patch.*`:

| Called from | Call |
| --- | --- |
| `ComboApplication.attachBaseContext` (app start) | `Loader.init(Context)` |
| okhttp (both copies), the account web view, `UnityWebRequest.runSafe` | `UrlHook.rewrite(String)` |
| `SdkActivity.onCreate` (login screen) | `ModeShow(Activity)`, `ModeDialog.show(Activity)` |

These classes live alone in `classes5.dex`. In the clone, they send everything to YuukiPS servers through a fixed host list.

Our `classes5.dex` keeps the same class and method names, so the game code stays untouched, but works differently:

- **Server dialog.** On the first screen it asks for:
  - the address, e.g. `192.168.178.30`
  - the HTTP port, default `8088`
  - HTTPS, off by default

  It then asks the server's `/status/server` and shows the version and players online. If the server does not answer, the dialog stays open with the error. The values are saved and filled in at the next start.
- **Waiting for the server.** Requests the game makes in the background wait until the server is confirmed. Nothing goes to the official servers in between.
- **Address rules.** Every host under these domains goes to the chosen server, with the path kept:
  - `yuanshen.com`
  - `hoyoverse.com`
  - `mihoyo.com`
  - `hoyolab.com`
  - `mihoyocloud.com`

  Download hosts (`autopatch…`, `…download…`) go to `<server>/mirror/…`.
- **Key swap.** `libyuukiverifyfix.so` from the clone stays. It swaps the official RSA key for the standard Grasscutter key, and it skips this only if `gios_patch.conf` says `official`. The patch therefore writes `mode=private` there.
- **Log.** `Android/data/com.yuuki.gios/files/gc_patch.log` lists every rewritten address.
- **Name.** The app is called "Grasscutter". The build renames the label "YuukiGI" in `resources.arsc` with `tools/rename_label.py`, which keeps the file stored uncompressed, as Android requires.

**Not covered:** addresses the game opens from native code without going through these Java calls. The clone has the same limit.

## Building

You need:
- a JDK (17 or newer)
- the Android command-line tools with `build-tools` and `platforms;android-35`:

  ```sh
  sdkmanager "build-tools;36.0.0" "platforms;android-35"
  ```
- `zip`

Then:

```sh
./build.sh                       # apk/720GI_OS_Clone_V3.apk -> out/Grasscutter-Android-7.2.0.apk
./build.sh in.apk out.apk        # other input or output
```

What the build does:
1. Compiles the patch.
2. Runs the address checks.
3. Turns the classes into `classes5.dex`.
4. Replaces that entry and the renamed `resources.arsc` in a copy of the input APK. All other entries are copied byte for byte: the clone's `resources.arsc` has a wrong CRC field, which Android ignores.
5. Aligns the APK and signs it.

The first build makes a new signing key in `keystore/`. The app's signature then differs from the clone's: uninstall the clone before installing this APK.

## Installing

- **Phone:** copy the APK over and open it, or use `adb install out/Grasscutter-Android-7.2.0.apk`.
- **Waydroid:**

  ```sh
  waydroid app install out/Grasscutter-Android-7.2.0.apk
  ```

  Waydroid needs the ARM translation libndk; the game hangs with libhoudini.

The package name stays `com.yuuki.gios`, so the app can be installed next to the official game.

## What the server needs

- The Grasscutter fork with the Android 7.2.0 region file (`data/version/7.2.0/OSRELAndroid7.2.0.json`).
- `server.http.mirrorPath` set to the mirror folder, e.g. `/opt/gc-mirror`.
- The mirror filled as described in `tools/android-mirror-7.2.0/README.md` of the Grasscutter repository.

## Credits

- [YuukiPS](https://github.com/YuukiPS): the 7.2 clone APK this build starts from. Its game-side
  hooks, the call names in `com.yuuki.patch.*` and `libyuukiverifyfix.so` are their work; this
  repository only replaces the Java part behind those calls. Get the clone from YuukiPS
  yourself: it is not part of this repository.
- [Grasscutter](https://github.com/Grasscutters/Grasscutter): the server.
