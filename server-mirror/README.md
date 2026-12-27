# server-mirror: what goes onto the server, and where

This folder holds a 1:1 copy of the download mirror on the server (the folder `server.http.mirrorPath` points to, e.g. `/opt/gc-mirror`). In the repository are only this README and `mirror.py`, which fills the folder; the game files stay local.

- It holds everything Android clients download from the server: about 81 GB for 7.3.0, with all four voice languages.
- To set up a new server, copy the folders `client_game_res` and `client_design_data` into its mirror folder.

## Filling this folder

One command, on Linux, Windows or macOS with Python 3. Run it in this folder:

```sh
python3 mirror.py
```

It guides you through everything:

1. **Asks where the game data comes from:** the Windows game of the same version, a phone or
   tablet over USB, or Waydroid on this computer.
   - Windows game: only its folder is needed, no Android device and no adb. The game data is the
     same for every platform. The script checks every file against the game's own list first.
     (Not tested on a phone yet.)
   - Phone and Waydroid need [adb](https://developer.android.com/tools/releases/platform-tools).
   - Phone: it shows how to turn on USB debugging and waits until the phone is connected and allowed.
   - Waydroid: it starts Waydroid if needed and connects to it. Waydroid then asks to allow USB
     debugging: tap "Allow" (tick "Always allow from this computer" so it does not ask again).
2. **Checks the game** (and offers to start it on a device). Its version
   decides which version the mirror gets (`versions/<version>.json` holds its numbers).
3. **Asks for the voice languages** the mirror gets (English, Japanese, Korean, Chinese, or all;
   all is the default). Players can only use the ones you pick. It shows which voices the device
   already has; the others come from the official server.
4. **Game data** (about 1.3 GB). It cannot be downloaded: its official path is not known. So it is
   copied from the Windows game, which has it from the start. With a device the
   script waits until the game on the device has downloaded it (it comes at the very end of the
   game's download) and shows how far the device is, then copies it.
5. **Graphics, audio and videos.** Files the device already has are copied; the rest is
   downloaded from the official server. Every file is checked against the official md5.
6. **Checks the mirror:** every file the lists name must be there with the right size.
7. **Writes `OSRELAndroid<version>.json`:** the finished region file for this mirror. Copy it into
   the server's folder `data/version/<version>`. `region-<version>.json` holds only its values.
   With the game data of the Windows game this file is needed, because the server's own one names
   the data from a device.

> [!IMPORTANT]
> - With the Windows game none of the points below matter: they are for a phone or Waydroid.
> - **Install the official game on the device first** (Play Store, or the APK of the version you
>   want). The script does not install it.
> - **The device needs the official game of the same version**, not our Grasscutter app (that one
>   downloads from your own mirror, which is still empty).
> - **Always pick "Full Resources"** in the game's download menu, so the mirror has everything
>   other players may need. The game downloads only after you log in with an official account.
> - **No root is needed.** Tested with Waydroid; with a phone not yet tested.

**How long this works.** Downloading needs the official 7.3.0 servers, so fill the mirror while
they are still online. Later it still works from a device that has the 7.3.0 game and its full
data and was not updated: `mirror.py` copies everything the device has. The game data also comes
from the Windows game 7.3.0, at any time.

Stopping (Ctrl+C) and running the same command again goes on where it stopped. Keep the game data
copy if it comes from a device: once the official servers move on, it is the only one.

Options:

| Option | What it does |
| --- | --- |
| `--device <serial>` | Use this adb device without asking (see `adb devices`). |
| `--languages en,ja` / `all` | Voice languages without asking (`en`, `ja`, `ko`, `zh`). |
| `--only res` / `--only data` | Only the graphics, audio and videos, or only the game data. |
| `--windows <folder>` | Copy the game data from the Windows game in this folder, e.g. `python3 mirror.py --windows "D:/Games/7.3.0"`. No device needed. |
| `--no-device` | No device: download graphics, audio and videos only. Needs the version, e.g. `python3 mirror.py 7.3.0 --no-device`. |
| `--data-from <folder>` | Copy the game data from a folder (the game's `files` folder copied from a device). Needs the version. |
| `--parallel <n>` | Parallel downloads (default 4). |
| `--to <folder>` | Fill another folder, e.g. `--to /opt/gc-mirror` on the server itself. |

## Contents

| Folder | Size | What it is | Can it be downloaded again? |
| --- | --- | --- | --- |
| `client_game_res/7.3_live/output_49816948_30cc7b4fba/client/Android/` | 79.9 GB, 1806 files + lists | Graphics, models, videos, music, all four voice languages | Yes, with `mirror.py`, as long as the official server still offers 7.3 |
| `client_design_data/7.3_live/output_49996788_0000000000/client/General/AssetBundles/` and `.../output_49994050_0000000000/client_silence/General/AssetBundles/` | 1.3 GB, 537 files + 2 lists | Game data (533 files) and silence data (4 files) | **No.** Copied from a device by `mirror.py`. From the Windows game the folders are `output_49815652_0000000000` and `output_49615968_0000000000`. |

The resource folder in detail:

```text
client_game_res/7.3_live/output_49816948_30cc7b4fba/client/Android/
├── res_versions_external, res_versions_medium, res_versions_streaming   lists
├── patch_node_versions, base_revision                                    lists
├── ctable.dat, hardware_model_config.json, vulkan_gpu_list_config.txt, svc_catalog
├── AssetBundles/blocks/NN/*.blk             graphics and models (637 files, 20.8 GB)
├── AudioAssets/*.pck, AudioAssets/*/        music and effects (7.7 GB)
├── AudioAssets/English(US)/  Japanese/  Korean/  Chinese/    voices (≈ 8–10 GB each)
└── VideoAssets/Android/*.usm                cutscenes (310 files, 15.6 GB)
```

**One silence file is older.** `blocks/00/29342328.blk` of the silence data exists on the device
only in the version that comes with the APK; the newer one in the official list is never
downloaded. With the official list the client stops with error -9011, because the file size never
matches. `mirror.py` therefore changes the list entry of such a file to the file the device has
(md5, `hash` = xxHash64, size), keeps the official list as `data_versions.official`, and writes
the matching values into `region-<version>.json`. 7.2 and 7.3 both have this. For 7.2 that gives the silence list md5
`9919a2ed2aa58aaeaa2b1e1671b0e26a` (hash `56c0b4d5cd98a2e0`, 521 bytes), the value in our region file.

The numbers come from the title screen of the official client (`OSRELAndroid7.3.0_R50044743_S49994050_D49996788`). The official suffixes of the game data and silence data are not known; `0000000000` is our own suffix, and the region file names it. The 7.2 client asked for these paths on the first phone test (2026-12-08).

## Copying it to a new server

Any server that runs Grasscutter works: Linux or Windows, a normal PC, a VM or a container.

1. **Make the mirror folder** with at least 100 GB free, e.g. `/opt/gc-mirror` (Linux) or
   `D:\gc-mirror` (Windows).
   - On Proxmox, a volume for a container is mounted right away and left out of backups:
     `pct set <ct> -mp0 local-lvm:100,mp=/opt/gc-mirror,backup=0`

2. **Copy the folders `client_game_res` and `client_design_data`** (about 81 GB, roughly
   15–30 minutes on a home network) into the mirror folder. The tools, APKs and this README
   are not needed there.
   - Linux server, from this PC over SSH:

     ```sh
     tar -C server-mirror -cf - client_game_res client_design_data |
         ssh <user>@<server> "tar -C /opt/gc-mirror -xf -"
     ```

   - Proxmox container: the same, with `ssh root@<proxmox-host> "pct exec <ct> -- tar -C /opt/gc-mirror -xf -"`
     on the right side.
   - Windows server: copy the folders `client_game_res` and `client_design_data` with the
     Explorer, a network share or a USB disk.

3. **Point Grasscutter at the mirror.** In `config.json`, set this under `server.http`, then
   restart Grasscutter:

   ```json
   "mirrorPath": "/opt/gc-mirror"
   ```

   On Windows, e.g. `"D:/gc-mirror"`.

4. **Check it.** Open this address in a browser. It must show a short JSON text,
   not an empty page:

   ```text
   http://<server>:8088/mirror/client_game_res/7.3_live/output_49816948_30cc7b4fba/client/Android/hardware_model_config.json
   ```

## Filling this folder again from the server

Copy the mirror back, e.g. from a Linux server:

```sh
ssh <user>@<server> "tar -C /opt/gc-mirror -cf - client_game_res client_design_data" |
    tar -C server-mirror -xf -
```

Tested so far only with a Linux server (a Debian container on Proxmox).
